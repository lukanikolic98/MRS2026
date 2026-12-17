package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.DishTypeRepository;
import com.whatscooking.repository.MealTypeRepository;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RecipeRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:recipes")
@AutoConfigureMockMvc
class RecipeTests {

	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4 };

	private static Path uploads;

	@DynamicPropertySource
	static void uploadsFolder(DynamicPropertyRegistry registry) throws IOException {
		uploads = Files.createTempDirectory("whatscooking-recipes");
		registry.add("app.uploads.dir", () -> uploads.toString());
	}

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private RecipeRepository recipes;

	@Autowired
	private MealTypeRepository mealTypes;

	@Autowired
	private DishTypeRepository dishTypes;

	@Autowired
	private DietTypeRepository dietTypes;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private RefreshTokenRepository refreshTokens;

	@Autowired
	private ActivationTokenRepository activationTokens;

	@Autowired
	private PasswordResetTokenRepository resetTokens;

	private Cookie access;

	@BeforeEach
	void createAuthor() throws Exception {
		try (var files = Files.list(uploads)) {
			files.forEach(file -> file.toFile().delete());
		}
		recipes.deleteAll();
		resetTokens.deleteAll();
		refreshTokens.deleteAll();
		activationTokens.deleteAll();
		users.deleteAll();
		User chef = new User();
		chef.setUsername("chef");
		chef.setEmail("chef@example.com");
		chef.setPasswordHash(passwordEncoder.encode("secret123"));
		chef.setRegion("Belgrade");
		chef.setEnabled(true);
		users.save(chef);
		access = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"chef\",\"password\":\"secret123\"}"))
				.andReturn().getResponse().getCookie("access_token");
	}

	@Test
	void publishesARecipeWithItsAuthorsRegionAndOpensIt() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.title").value("Pancakes"))
				.andExpect(jsonPath("$.author").value("chef"))
				.andExpect(jsonPath("$.servings").value(4))
				.andExpect(jsonPath("$.totalTimeSeconds").value(1800))
				.andExpect(jsonPath("$.region").value("Belgrade"))
				.andExpect(jsonPath("$.dietTypes.length()").value(2))
				.andExpect(jsonPath("$.mainPhoto").value(org.hamcrest.Matchers.startsWith("/api/images/")))
				.andReturn().getResponse().getHeader("Location");

		String photo = mvc.perform(get(location).cookie(access)).andExpect(status().isOk())
				.andExpect(jsonPath("$.mealType.name").value("Breakfast"))
				.andExpect(jsonPath("$.dishType.name").value("Pancakes"))
				.andReturn().getResponse().getContentAsString().replaceAll(".*\"mainPhoto\":\"([^\"]+)\".*", "$1");
		mvc.perform(get(photo)).andExpect(status().isOk()).andExpect(content().bytes(PNG));
		mvc.perform(get("/api/profile/me").cookie(access)).andExpect(jsonPath("$.publishedRecipes").value(1));
	}

	@Test
	void keepsTheRegionTheAuthorHadWhenPublishing() throws Exception {
		publish(validJson(), PNG).andExpect(status().isCreated());
		User chef = users.findByUsernameIgnoreCase("chef").orElseThrow();
		chef.setRegion("Novi Sad");
		users.save(chef);
		publish(validJson(), PNG).andExpect(status().isCreated()).andExpect(jsonPath("$.region").value("Novi Sad"));

		assertThat(recipes.findAll()).extracting("region").containsExactlyInAnyOrder("Belgrade", "Novi Sad");
	}

	@Test
	void anAuthorWithoutARegionPublishesWithoutOne() throws Exception {
		User chef = users.findByUsernameIgnoreCase("chef").orElseThrow();
		chef.setRegion(null);
		users.save(chef);

		publish(validJson(), PNG).andExpect(status().isCreated()).andExpect(jsonPath("$.region").isEmpty());
	}

	@Test
	void anEmptyFormIsRefusedFieldByField() throws Exception {
		publish("{}", null).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.title").exists())
				.andExpect(jsonPath("$.errors.mealTypeId").exists())
				.andExpect(jsonPath("$.errors.dishTypeId").exists())
				.andExpect(jsonPath("$.errors.dietTypeIds").exists())
				.andExpect(jsonPath("$.errors.servings").exists())
				.andExpect(jsonPath("$.errors.totalTimeSeconds").exists());
		assertThat(recipes.count()).isZero();
	}

	@Test
	void aRecipeNeedsAUsablePhoto() throws Exception {
		publish(validJson(), null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.photo").exists());
		publish(validJson(), "not an image".getBytes()).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.photo").exists());
		assertThat(recipes.count()).isZero();
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isZero();
		}
	}

	@Test
	void refusesValuesOutOfRangeAndUnknownChoices() throws Exception {
		publish(validJson().replace("\"servings\":4", "\"servings\":0"), PNG).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.servings").exists());
		publish(validJson().replace("\"totalTimeSeconds\":1800", "\"totalTimeSeconds\":30"), PNG)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.totalTimeSeconds").exists());
		publish(validJson().replace("\"title\":\"Pancakes\"", "\"title\":\"   \""), PNG)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.title").exists());
		publish(validJson().replaceFirst("\"mealTypeId\":\\d+", "\"mealTypeId\":999999"), PNG)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.mealTypeId").exists());
		publish(validJson().replaceFirst("\"dietTypeIds\":\\[[^]]*]", "\"dietTypeIds\":[999999]"), PNG)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.dietTypeIds").exists());
		assertThat(recipes.count()).isZero();
	}

	@Test
	void needsALoginAndTheCsrfToken() throws Exception {
		mvc.perform(multipart("/api/recipes").file(recipePart(validJson())).file(photoPart(PNG)).with(csrf()))
				.andExpect(status().isUnauthorized());
		mvc.perform(multipart("/api/recipes").file(recipePart(validJson())).file(photoPart(PNG)).cookie(access))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/recipes/1")).andExpect(status().isUnauthorized());
	}

	@Test
	void anUnknownRecipeIsNotFound() throws Exception {
		mvc.perform(get("/api/recipes/999999").cookie(access)).andExpect(status().isNotFound());
	}

	private String validJson() {
		return "{\"title\":\"Pancakes\",\"mealTypeId\":%d,\"dishTypeId\":%d,\"dietTypeIds\":[%d,%d],\"servings\":4,\"totalTimeSeconds\":1800}"
				.formatted(mealTypes.findByNameIgnoreCase("Breakfast").orElseThrow().getId(),
						dishTypes.findByNameIgnoreCase("Pancakes").orElseThrow().getId(),
						dietTypes.findByNameIgnoreCase("Vegetarian").orElseThrow().getId(),
						dietTypes.findByNameIgnoreCase("Non-lenten").orElseThrow().getId());
	}

	private ResultActions publish(String json, byte[] photo) throws Exception {
		var request = multipart("/api/recipes").file(recipePart(json)).with(csrf()).cookie(access);
		if (photo != null) {
			request.file(photoPart(photo));
		}
		return mvc.perform(request);
	}

	private static MockMultipartFile recipePart(String json) {
		return new MockMultipartFile("recipe", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes());
	}

	private static MockMultipartFile photoPart(byte[] bytes) {
		return new MockMultipartFile("photo", "dish.png", "image/png", bytes);
	}
}
