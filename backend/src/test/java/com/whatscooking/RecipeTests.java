package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
	private com.whatscooking.repository.FavoriteRepository favorites;

	@Autowired
	private MealTypeRepository mealTypes;

	@Autowired
	private DishTypeRepository dishTypes;

	@Autowired
	private DietTypeRepository dietTypes;

	@Autowired
	private com.whatscooking.repository.IngredientRepository ingredients;

	@Autowired
	private com.whatscooking.repository.MeasurementUnitRepository units;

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
		favorites.deleteAll();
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
	void savesIngredientsWithQuantitiesUnitsAndSaltToTaste() throws Exception {
		String lines = "[%s,%s,%s]".formatted(line("Wheat flour", "500", "Gram"), line("Milk", "250", "Milliliter"),
				line("Salt", null, "Pinch"));

		String location = publish(withIngredients(lines), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.ingredients.length()").value(3))
				.andExpect(jsonPath("$.ingredients[0].name").value("Wheat flour"))
				.andExpect(jsonPath("$.ingredients[0].quantity").value(500))
				.andExpect(jsonPath("$.ingredients[0].unit.symbol").value("g"))
				.andExpect(jsonPath("$.ingredients[2].name").value("Salt"))
				.andExpect(jsonPath("$.ingredients[2].quantity").isEmpty())
				.andReturn().getResponse().getHeader("Location");

		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.ingredients.length()").value(3))
				.andExpect(jsonPath("$.ingredients[1].name").value("Milk"))
				.andExpect(jsonPath("$.ingredients[1].quantity").value(250));
		mvc.perform(get(location).cookie(access)).andExpect(content().string(org.hamcrest.Matchers.containsString("\"quantity\":500,")));
	}

	@Test
	void allergensComeFromTheIngredientsOnPublishingAndWhenOpened() throws Exception {
		String lines = "[%s,%s,%s,%s]".formatted(line("Milk", "250", "Milliliter"),
				line("Wheat flour", "500", "Gram"), line("Mayonnaise", "50", "Gram"), line("Butter", "20", "Gram"));

		String location = publish(withIngredients(lines), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.allergens.length()").value(4))
				.andExpect(jsonPath("$.allergens[*].name")
						.value(org.hamcrest.Matchers.contains("Eggs", "Gluten", "Milk", "Mustard")))
				.andReturn().getResponse().getHeader("Location");

		// Mayonnaise brings two allergens, and Milk and Butter bring Milk only once.
		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.allergens.length()").value(4));
	}

	@Test
	void aRecipeWithoutAllergenIngredientsHasNone() throws Exception {
		publish(withIngredients("[" + line("Rice", "200", "Gram") + "]"), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.allergens").isEmpty());
		publish(validJson(), PNG).andExpect(status().isCreated()).andExpect(jsonPath("$.allergens").isEmpty());
	}

	@Test
	void allergensFollowTheIngredientsWhenTheyChange() throws Exception {
		publish(withIngredients("[" + line("Milk", "1", "Liter") + "," + line("Wheat flour", "1", "Gram") + "]"), PNG)
				.andExpect(status().isCreated());
		var recipe = recipes.findAll().get(0);
		assertThat(recipeAllergens(recipe.getId())).containsExactly("Gluten", "Milk");

		// Removing the milk line, as the edit story will, changes the allergens at once.
		removeLine(recipe.getId(), "Milk");

		assertThat(recipeAllergens(recipe.getId())).containsExactly("Gluten");
	}

	@Test
	void savesStepsInTheOrderGiven() throws Exception {
		String steps = "[%s,%s,%s]".formatted(step("Make the dough", "Mix everything.", "NO_HEAT", null),
				step("Rest", "Let it rest.", "NO_HEAT", 1200), step(null, "Bake until golden.", "BAKING", 1500));

		String location = publish(withSteps(steps), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.steps.length()").value(3))
				.andExpect(jsonPath("$.steps[0].position").value(1))
				.andExpect(jsonPath("$.steps[0].title").value("Make the dough"))
				.andExpect(jsonPath("$.steps[0].durationSeconds").isEmpty())
				.andExpect(jsonPath("$.steps[2].position").value(3))
				.andExpect(jsonPath("$.steps[2].title").isEmpty())
				.andExpect(jsonPath("$.steps[2].preparationType.name").value("Baking"))
				.andExpect(jsonPath("$.steps[2].durationSeconds").value(1500))
				.andReturn().getResponse().getHeader("Location");

		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.steps.length()").value(3))
				.andExpect(jsonPath("$.steps[1].text").value("Let it rest."));
	}

	@Test
	void aStepThatUsesHeatNeedsADuration() throws Exception {
		for (String type : new String[] { "COOKING", "BAKING", "FRYING", "STEWING", "GRILLING", "BREADING", "STEAMING" }) {
			publish(withSteps("[" + step("A", "Do it.", type, null) + "]"), PNG).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors['steps[0].durationSeconds']").value("Enter a duration"));
		}
		publish(withSteps("[" + step("A", "Do it.", "OTHER", null) + "]"), PNG).andExpect(status().isCreated());
		publish(withSteps("[" + step("A", "Do it.", "NO_HEAT", null) + "]"), PNG).andExpect(status().isCreated());
		assertThat(recipes.count()).isEqualTo(2);
	}

	@Test
	void refusesIncompleteOrUnknownSteps() throws Exception {
		publish(withSteps("[" + step("A", "  ", "NO_HEAT", null) + "]"), PNG).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['steps[0].text']").exists());
		publish(withSteps("[{\"text\":\"Do it.\"}]"), PNG).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['steps[0].preparationType']").exists());
		publish(withSteps("[" + step("A", "Do it.", "TELEPORTING", null) + "]"), PNG)
				.andExpect(status().isBadRequest());
		publish(withSteps("[" + step("A", "Do it.", "BAKING", 0) + "]"), PNG).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['steps[0].durationSeconds']").exists());
		assertThat(recipes.count()).isZero();
	}

	@Test
	void theTotalTimeIsTheSumOfTheStepTimesWhenTheyHaveOne() throws Exception {
		// The form sent 1800, but the steps add up to 2700.
		String steps = "[%s,%s,%s]".formatted(step("A", "Mix.", "NO_HEAT", null), step("B", "Rest.", "NO_HEAT", 1200),
				step("C", "Bake.", "BAKING", 1500));
		publish(withSteps(steps), PNG).andExpect(status().isCreated()).andExpect(jsonPath("$.totalTimeSeconds").value(2700));

		// Without any step time, the time that was sent is kept.
		publish(withSteps("[" + step("A", "Mix.", "NO_HEAT", null) + "]"), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalTimeSeconds").value(1800));
	}

	@Test
	void refusesStepTimesThatAddUpToMoreThanThirtyDays() throws Exception {
		// Each step is allowed up to 7 days, but six steps of 6 days are more than 30 together.
		String steps = "[" + String.join(",", java.util.Collections.nCopies(6, step("A", "Wait.", "OTHER", 518_400))) + "]";
		publish(withSteps(steps), PNG).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.totalTimeSeconds").value("The steps add up to more than 30 days"));
		assertThat(recipes.count()).isZero();
	}

	@Test
	void savesPhotosWithTheirSteps() throws Exception {
		String steps = "[%s,%s,%s]".formatted(step("A", "Mix.", "NO_HEAT", null), step("B", "Rest.", "NO_HEAT", null),
				step("C", "Bake.", "BAKING", 600));

		String location = publishWithStepPhotos(withSteps(steps), java.util.Map.of(0, 2, 2, 1))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.steps[0].photos.length()").value(2))
				.andExpect(jsonPath("$.steps[0].photos[0]").value(org.hamcrest.Matchers.startsWith("/api/images/")))
				.andExpect(jsonPath("$.steps[1].photos").isEmpty())
				.andExpect(jsonPath("$.steps[2].photos.length()").value(1)).andReturn().getResponse()
				.getHeader("Location");

		// Opening the recipe again gives the same photos, each one once and in the same order.
		String body = mvc.perform(get(location).cookie(access)).andExpect(status().isOk())
				.andExpect(jsonPath("$.steps[0].photos.length()").value(2))
				.andExpect(jsonPath("$.steps[2].photos.length()").value(1)).andReturn().getResponse()
				.getContentAsString();
		String first = com.jayway.jsonpath.JsonPath.read(body, "$.steps[0].photos[0]");
		mvc.perform(get(first)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isEqualTo(4);
		}
	}

	@Test
	void aStepPhotoThatIsNotAnImageStopsThePublishingAndLeavesNoFiles() throws Exception {
		var request = multipart("/api/recipes")
				.file(recipePart(withSteps("[" + step("A", "Mix.", "NO_HEAT", null) + "]")))
				.file(photoPart(PNG))
				.file(new MockMultipartFile("stepPhotos[0]", "a.png", "image/png", PNG))
				.file(new MockMultipartFile("stepPhotos[0]", "notes.png", "image/png", "not an image".getBytes()))
				.with(csrf()).cookie(access);

		mvc.perform(request).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['stepPhotos[0]']").value("Use a PNG, JPEG, WebP or GIF image"));

		assertThat(recipes.count()).isZero();
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isZero();
		}
	}

	@Test
	void refusesPhotosForAStepThatDoesNotExistOrTooManyPhotos() throws Exception {
		String one = withSteps("[" + step("A", "Mix.", "NO_HEAT", null) + "]");
		publishWithStepPhotos(one, java.util.Map.of(1, 1)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['stepPhotos[1]']").value("There is no such step"));
		publishWithStepPhotos(one, java.util.Map.of(0, 11)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['stepPhotos[0]']").value("Use at most 10 photos per step"));
		publishWithStepPhotos(one, java.util.Map.of(0, 10)).andExpect(status().isCreated());
		assertThat(recipes.count()).isEqualTo(1);
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isEqualTo(11);
		}
	}

	@Test
	void savesTheStoryAndTheAdditionalPhotos() throws Exception {
		var request = multipart("/api/recipes")
				.file(recipePart(validJson().replaceFirst("}$", ",\"story\":\"  My grandmother's recipe.  \"}")))
				.file(photoPart(PNG)).file(new MockMultipartFile("extraPhotos", "a.png", "image/png", PNG))
				.file(new MockMultipartFile("extraPhotos", "b.png", "image/png", PNG)).with(csrf()).cookie(access);

		String location = mvc.perform(request).andExpect(status().isCreated())
				.andExpect(jsonPath("$.story").value("My grandmother's recipe."))
				.andExpect(jsonPath("$.photos.length()").value(2))
				.andExpect(jsonPath("$.photos[0]").value(org.hamcrest.Matchers.startsWith("/api/images/")))
				.andReturn().getResponse().getHeader("Location");

		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.story").value("My grandmother's recipe."))
				.andExpect(jsonPath("$.photos.length()").value(2));
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isEqualTo(3);
		}
	}

	@Test
	void aRecipeWithoutAStoryOrAdditionalPhotosHasNeither() throws Exception {
		publish(validJson().replaceFirst("}$", ",\"story\":\"   \"}"), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.story").isEmpty()).andExpect(jsonPath("$.photos").isEmpty());
		publish(validJson(), PNG).andExpect(status().isCreated()).andExpect(jsonPath("$.story").isEmpty());
	}

	@Test
	void refusesAStoryThatIsTooLongAndBadOrTooManyAdditionalPhotos() throws Exception {
		publish(validJson().replaceFirst("}$", ",\"story\":\"" + "x".repeat(5001) + "\"}"), PNG)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.story").exists());

		var notAnImage = multipart("/api/recipes").file(recipePart(validJson())).file(photoPart(PNG))
				.file(new MockMultipartFile("extraPhotos", "a.png", "image/png", PNG))
				.file(new MockMultipartFile("extraPhotos", "b.png", "image/png", "nope".getBytes())).with(csrf())
				.cookie(access);
		mvc.perform(notAnImage).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.extraPhotos").value("Use a PNG, JPEG, WebP or GIF image"));

		var tooMany = multipart("/api/recipes").file(recipePart(validJson())).file(photoPart(PNG)).with(csrf())
				.cookie(access);
		for (int i = 0; i < 11; i++) {
			tooMany.file(new MockMultipartFile("extraPhotos", "a.png", "image/png", PNG));
		}
		mvc.perform(tooMany).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.extraPhotos").value("Use at most 10 additional photos"));

		assertThat(recipes.count()).isZero();
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isZero();
		}
	}

	@Test
	void listsTheRecipesOnAProfileNewestFirst() throws Exception {
		publish(validJson().replace("Pancakes", "First"), PNG).andExpect(status().isCreated());
		publish(validJson().replace("Pancakes", "Second"), PNG).andExpect(status().isCreated());

		mvc.perform(get("/api/profile/chef/recipes").cookie(access)).andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.items[0].title").value("Second"))
				.andExpect(jsonPath("$.items[1].title").value("First"))
				.andExpect(jsonPath("$.items[0].mealType.name").value("Breakfast"))
				.andExpect(jsonPath("$.items[0].dietTypes.length()").value(2))
				.andExpect(jsonPath("$.items[0].servings").value(4)).andExpect(jsonPath("$.items[0].totalTimeSeconds").value(1800))
				.andExpect(jsonPath("$.items[0].mainPhoto").value(org.hamcrest.Matchers.startsWith("/api/images/")))
				.andExpect(jsonPath("$.items[0].id").isNumber());
		// The name is not case sensitive, like on the profile page.
		mvc.perform(get("/api/profile/CHEF/recipes").cookie(access)).andExpect(jsonPath("$.items.length()").value(2));
	}

	@Test
	void aProfileListsOnlyItsOwnRecipesAndIsEmptyWithoutAny() throws Exception {
		publish(validJson(), PNG).andExpect(status().isCreated());
		User other = new User();
		other.setUsername("baker");
		other.setEmail("baker@example.com");
		other.setPasswordHash(passwordEncoder.encode("secret123"));
		other.setEnabled(true);
		users.save(other);

		mvc.perform(get("/api/profile/baker/recipes").cookie(access)).andExpect(status().isOk())
				.andExpect(jsonPath("$.items").isEmpty());
		mvc.perform(get("/api/profile/chef/recipes").cookie(access)).andExpect(jsonPath("$.items.length()").value(1));
	}

	@Test
	void theListsOfRecipesComePageByPage() throws Exception {
		for (int i = 1; i <= 12; i++) {
			String location = publish(validJson().replace("Pancakes", "Recipe " + i), PNG)
					.andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
			mvc.perform(put(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		}

		for (String list : new String[] { "/api/profile/chef/recipes", "/api/favorites" }) {
			mvc.perform(get(list).cookie(access)).andExpect(jsonPath("$.items.length()").value(10))
					.andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.totalPages").value(2))
					.andExpect(jsonPath("$.totalItems").value(12)).andExpect(jsonPath("$.items[0].title").value("Recipe 12"));
			mvc.perform(get(list + "?page=2").cookie(access)).andExpect(jsonPath("$.items.length()").value(2))
					.andExpect(jsonPath("$.page").value(2)).andExpect(jsonPath("$.items[0].title").value("Recipe 2"))
					.andExpect(jsonPath("$.items[1].title").value("Recipe 1"));
			// A page that is too high gives the last page, and one below the first gives the first.
			mvc.perform(get(list + "?page=99").cookie(access)).andExpect(jsonPath("$.page").value(2))
					.andExpect(jsonPath("$.items.length()").value(2));
			mvc.perform(get(list + "?page=0").cookie(access)).andExpect(jsonPath("$.page").value(1));
			mvc.perform(get(list + "?page=-3").cookie(access)).andExpect(jsonPath("$.page").value(1));
			mvc.perform(get(list + "?page=abc").cookie(access)).andExpect(status().isBadRequest());
		}
	}

	@Test
	void anEmptyListIsOnePageWithNoItems() throws Exception {
		mvc.perform(get("/api/favorites?page=5").cookie(access)).andExpect(status().isOk())
				.andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.totalPages").value(0))
				.andExpect(jsonPath("$.totalItems").value(0));
	}

	@Test
	void theRecipesOfAnUnknownOrInactiveUserAreNotFoundAndALoginIsNeeded() throws Exception {
		User inactive = new User();
		inactive.setUsername("ghost");
		inactive.setEmail("ghost@example.com");
		inactive.setPasswordHash(passwordEncoder.encode("secret123"));
		inactive.setEnabled(false);
		users.save(inactive);

		mvc.perform(get("/api/profile/nobody/recipes").cookie(access)).andExpect(status().isNotFound());
		mvc.perform(get("/api/profile/ghost/recipes").cookie(access)).andExpect(status().isNotFound());
		mvc.perform(get("/api/profile/chef/recipes")).andExpect(status().isUnauthorized());
	}

	@Test
	void theAuthorDeletesARecipeAndItDisappearsEverywhere() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");
		publish(validJson().replace("Pancakes", "Second"), PNG).andExpect(status().isCreated());

		mvc.perform(delete(location).with(csrf()).cookie(access)).andExpect(status().isNoContent());

		mvc.perform(get(location).cookie(access)).andExpect(status().isNotFound());
		mvc.perform(get("/api/profile/chef/recipes").cookie(access)).andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].title").value("Second"));
		mvc.perform(get("/api/profile/me").cookie(access)).andExpect(jsonPath("$.publishedRecipes").value(1));
		// Soft delete: the recipe and its photo stay stored, only marked as deleted.
		assertThat(recipes.count()).isEqualTo(2);
		assertThat(recipes.findAll()).filteredOn(r -> r.getDeletedAt() != null).hasSize(1);
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isEqualTo(2);
		}
	}

	@Test
	void onlyTheAuthorCanDeleteARecipe() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");
		User other = new User();
		other.setUsername("baker");
		other.setEmail("baker@example.com");
		other.setPasswordHash(passwordEncoder.encode("secret123"));
		other.setEnabled(true);
		users.save(other);
		Cookie otherAccess = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"baker\",\"password\":\"secret123\"}")).andReturn().getResponse()
				.getCookie("access_token");

		mvc.perform(delete(location).with(csrf()).cookie(otherAccess)).andExpect(status().isForbidden());
		mvc.perform(delete(location).with(csrf())).andExpect(status().isUnauthorized());

		mvc.perform(get(location).cookie(access)).andExpect(status().isOk());
		assertThat(recipes.findAll()).allMatch(r -> r.getDeletedAt() == null);
	}

	@Test
	void deletingAnUnknownOrAlreadyDeletedRecipeIsNotFound() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");

		mvc.perform(delete("/api/recipes/999999").with(csrf()).cookie(access)).andExpect(status().isNotFound());
		mvc.perform(delete(location).with(csrf()).cookie(access)).andExpect(status().isNoContent());
		mvc.perform(delete(location).with(csrf()).cookie(access)).andExpect(status().isNotFound());
	}

	@Test
	void deletingNeedsTheCsrfToken() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");

		mvc.perform(delete(location).cookie(access)).andExpect(status().isForbidden());
		mvc.perform(get(location).cookie(access)).andExpect(status().isOk());
	}

	@Test
	void theAuthorEditsEveryPartOfARecipeAndKeepsItsRegionAndDate() throws Exception {
		String original = withIngredients("[" + line("Milk", "250", "Milliliter") + "]")
				.replaceFirst("}$", ",\"story\":\"Old story\",\"steps\":[" + step("A", "Mix.", "NO_HEAT", null) + "]}");
		String body = publish(original, PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
		String createdAt = com.jayway.jsonpath.JsonPath
				.read(mvc.perform(get("/api/recipes/" + id).cookie(access)).andReturn().getResponse().getContentAsString(), "$.createdAt");
		String cover = com.jayway.jsonpath.JsonPath.read(body, "$.mainPhoto");
		users.findByUsernameIgnoreCase("chef").ifPresent(chef -> {
			chef.setRegion("Nis");
			users.save(chef);
		});

		String edited = withIngredients("[" + line("Wheat flour", "500", "Gram") + "]")
				.replace("Pancakes", "Better pancakes").replace("\"servings\":4", "\"servings\":6")
				.replaceFirst("}$", ",\"story\":\"New story\",\"steps\":[" + step("B", "Bake.", "BAKING", 600) + ","
						+ step(null, "Serve.", "NO_HEAT", null) + "]}");
		update(id, edited, null, access).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Better pancakes"))
				.andExpect(jsonPath("$.servings").value(6)).andExpect(jsonPath("$.story").value("New story"))
				.andExpect(jsonPath("$.totalTimeSeconds").value(600)).andExpect(jsonPath("$.mainPhoto").value(cover))
				.andExpect(jsonPath("$.region").value("Belgrade")).andExpect(jsonPath("$.createdAt").value(createdAt))
				.andExpect(jsonPath("$.ingredients.length()").value(1))
				.andExpect(jsonPath("$.ingredients[0].name").value("Wheat flour"))
				.andExpect(jsonPath("$.steps.length()").value(2)).andExpect(jsonPath("$.steps[0].text").value("Bake."))
				.andExpect(jsonPath("$.steps[1].position").value(2));

		mvc.perform(get("/api/recipes/" + id).cookie(access)).andExpect(jsonPath("$.title").value("Better pancakes"))
				.andExpect(jsonPath("$.allergens[0].name").value("Gluten"));
		assertThat(recipes.count()).isEqualTo(1);
	}

	@Test
	void editingKeepsTheListedPhotosAddsNewOnesAndKeepsTheCoverWhenNoneIsSent() throws Exception {
		var create = multipart("/api/recipes")
				.file(recipePart(withSteps("[" + step("A", "Mix.", "NO_HEAT", null) + "," + step("B", "Serve.", "NO_HEAT", null) + "]")))
				.file(photoPart(PNG)).file(new MockMultipartFile("extraPhotos", "a.png", "image/png", PNG))
				.file(new MockMultipartFile("extraPhotos", "b.png", "image/png", PNG))
				.file(new MockMultipartFile("stepPhotos[0]", "s1.png", "image/png", PNG))
				.file(new MockMultipartFile("stepPhotos[0]", "s2.png", "image/png", PNG))
				.with(csrf()).cookie(access);
		String body = mvc.perform(create).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
		String cover = com.jayway.jsonpath.JsonPath.read(body, "$.mainPhoto");
		String extraB = com.jayway.jsonpath.JsonPath.read(body, "$.photos[1]");
		String stepOne = com.jayway.jsonpath.JsonPath.read(body, "$.steps[0].photos[0]");
		String stepTwo = com.jayway.jsonpath.JsonPath.read(body, "$.steps[0].photos[1]");

		// The steps swap places: the kept photo goes with the step it was moved to.
		String json = validJson().replaceFirst("}$", ",\"keepPhotos\":[\"" + extraB + "\"],\"steps\":["
				+ step("B", "Serve.", "NO_HEAT", null) + "," + stepKeeping("A", "Mix.", stepTwo) + "]}");
		var edit = multipart(org.springframework.http.HttpMethod.PUT, "/api/recipes/" + id).file(recipePart(json))
				.file(new MockMultipartFile("extraPhotos", "c.png", "image/png", PNG))
				.file(new MockMultipartFile("stepPhotos[0]", "n.png", "image/png", PNG)).with(csrf()).cookie(access);
		String after = mvc.perform(edit).andExpect(status().isOk()).andExpect(jsonPath("$.mainPhoto").value(cover))
				.andExpect(jsonPath("$.photos.length()").value(2)).andExpect(jsonPath("$.photos[0]").value(extraB))
				.andExpect(jsonPath("$.steps[0].photos.length()").value(1))
				.andExpect(jsonPath("$.steps[1].photos.length()").value(1))
				.andExpect(jsonPath("$.steps[1].photos[0]").value(stepTwo)).andReturn().getResponse()
				.getContentAsString();

		assertThat(after).doesNotContain(stepOne);
		// Nothing is deleted from the disk, the recipe only stops using the photos.
		try (var files = Files.list(uploads)) {
			assertThat(files.count()).isEqualTo(7);
		}
	}

	@Test
	void aNewCoverPhotoReplacesTheOldOne() throws Exception {
		String body = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
		String cover = com.jayway.jsonpath.JsonPath.read(body, "$.mainPhoto");

		String after = update(id, validJson(), PNG, access).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();

		assertThat((String) com.jayway.jsonpath.JsonPath.read(after, "$.mainPhoto")).isNotEqualTo(cover);
		update(id, validJson(), "not an image".getBytes(), access).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.photo").exists());
		mvc.perform(get("/api/recipes/" + id).cookie(access))
				.andExpect(jsonPath("$.mainPhoto").value((String) com.jayway.jsonpath.JsonPath.read(after, "$.mainPhoto")));
	}

	@Test
	void editingUsesTheSameValidationAsPublishingAndChangesNothingWhenItFails() throws Exception {
		String body = publish(withSteps("[" + step("A", "Mix.", "NO_HEAT", null) + "]"), PNG)
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
		String ownPhoto = com.jayway.jsonpath.JsonPath.read(body, "$.mainPhoto");

		update(id, validJson().replace("\"title\":\"Pancakes\"", "\"title\":\"  \""), null, access)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.title").exists());
		update(id, validJson().replace("\"servings\":4", "\"servings\":0"), null, access)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.servings").exists());
		update(id, withSteps("[" + step("A", "Mix.", "BAKING", null) + "]"), null, access)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['steps[0].durationSeconds']").value("Enter a duration"));
		// Only photos the recipe already has can be kept, not the photo of another recipe.
		update(id, validJson().replaceFirst("}$", ",\"keepPhotos\":[\"" + ownPhoto + "\"]}"), null, access)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.extraPhotos").value("There is no such photo"));
		update(id, withSteps("[" + stepKeeping("A", "Mix.", ownPhoto) + "]"), null, access)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['stepPhotos[0]']").value("There is no such photo"));

		mvc.perform(get("/api/recipes/" + id).cookie(access)).andExpect(jsonPath("$.title").value("Pancakes"))
				.andExpect(jsonPath("$.servings").value(4)).andExpect(jsonPath("$.steps.length()").value(1));
	}

	@Test
	void keptAndNewPhotosTogetherCannotPassTheLimits() throws Exception {
		var create = multipart("/api/recipes").file(recipePart(withSteps("[" + step("A", "Mix.", "NO_HEAT", null) + "]")))
				.file(photoPart(PNG)).with(csrf()).cookie(access);
		for (int i = 0; i < 10; i++) {
			create.file(new MockMultipartFile("extraPhotos", "e.png", "image/png", PNG));
			create.file(new MockMultipartFile("stepPhotos[0]", "s.png", "image/png", PNG));
		}
		String body = mvc.perform(create).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
		java.util.List<String> extras = com.jayway.jsonpath.JsonPath.read(body, "$.photos");
		java.util.List<String> stepPhotos = com.jayway.jsonpath.JsonPath.read(body, "$.steps[0].photos");
		String keepExtras = "\"keepPhotos\":[" + extras.stream().map(u -> "\"" + u + "\"").collect(java.util.stream.Collectors.joining(",")) + "]";
		String stepJson = "{\"title\":\"A\",\"text\":\"Mix.\",\"preparationType\":\"NO_HEAT\",\"durationSeconds\":null,\"keepPhotos\":["
				+ stepPhotos.stream().map(u -> "\"" + u + "\"").collect(java.util.stream.Collectors.joining(",")) + "]}";
		String json = validJson().replaceFirst("}$", "," + keepExtras + ",\"steps\":[" + stepJson + "]}");

		var tooManyExtras = multipart(org.springframework.http.HttpMethod.PUT, "/api/recipes/" + id).file(recipePart(json))
				.file(new MockMultipartFile("extraPhotos", "x.png", "image/png", PNG)).with(csrf()).cookie(access);
		mvc.perform(tooManyExtras).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.extraPhotos").value("Use at most 10 additional photos"));
		var tooManyStepPhotos = multipart(org.springframework.http.HttpMethod.PUT, "/api/recipes/" + id).file(recipePart(json))
				.file(new MockMultipartFile("stepPhotos[0]", "x.png", "image/png", PNG)).with(csrf()).cookie(access);
		mvc.perform(tooManyStepPhotos).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['stepPhotos[0]']").value("Use at most 10 photos per step"));
		update(id, json, null, access).andExpect(status().isOk());
	}

	@Test
	void onlyTheAuthorCanEditARecipe() throws Exception {
		String body = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
		User other = new User();
		other.setUsername("baker");
		other.setEmail("baker@example.com");
		other.setPasswordHash(passwordEncoder.encode("secret123"));
		other.setEnabled(true);
		users.save(other);
		Cookie otherAccess = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"baker\",\"password\":\"secret123\"}")).andReturn().getResponse()
				.getCookie("access_token");
		String changed = validJson().replace("Pancakes", "Hijacked");

		update(id, changed, null, otherAccess).andExpect(status().isForbidden());
		mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/recipes/" + id).file(recipePart(changed))
				.with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/recipes/" + id).file(recipePart(changed))
				.cookie(access)).andExpect(status().isForbidden());

		mvc.perform(get("/api/recipes/" + id).cookie(access)).andExpect(jsonPath("$.title").value("Pancakes"));
	}

	@Test
	void aDeletedOrUnknownRecipeCannotBeEdited() throws Exception {
		String body = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString();
		long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();

		update(999999, validJson(), null, access).andExpect(status().isNotFound());
		mvc.perform(delete("/api/recipes/" + id).with(csrf()).cookie(access)).andExpect(status().isNoContent());
		update(id, validJson(), null, access).andExpect(status().isNotFound());
	}

	@Test
	void aRecipeCanBeMarkedAndUnmarkedAsAFavoriteAndTheStateStays() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");
		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.favorite").value(false));

		mvc.perform(put(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		// Marking it again is fine and does not add a second favorite.
		mvc.perform(put(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());

		assertThat(favorites.count()).isEqualTo(1);
		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.favorite").value(true));
		// The mark is kept when the recipe is edited.
		String id = location.substring(location.lastIndexOf('/') + 1);
		update(Long.parseLong(id), validJson(), null, access).andExpect(jsonPath("$.favorite").value(true));

		mvc.perform(delete(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		mvc.perform(delete(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		assertThat(favorites.count()).isZero();
		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.favorite").value(false));
	}

	@Test
	void aFavoriteBelongsToOneUserOnly() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");
		User other = new User();
		other.setUsername("baker");
		other.setEmail("baker@example.com");
		other.setPasswordHash(passwordEncoder.encode("secret123"));
		other.setEnabled(true);
		users.save(other);
		Cookie otherAccess = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"baker\",\"password\":\"secret123\"}")).andReturn().getResponse()
				.getCookie("access_token");

		mvc.perform(put(location + "/favorite").with(csrf()).cookie(otherAccess)).andExpect(status().isNoContent());

		mvc.perform(get(location).cookie(otherAccess)).andExpect(jsonPath("$.favorite").value(true));
		mvc.perform(get(location).cookie(access)).andExpect(jsonPath("$.favorite").value(false));
		// Unmarking changes only my own mark.
		mvc.perform(delete(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		mvc.perform(get(location).cookie(otherAccess)).andExpect(jsonPath("$.favorite").value(true));
	}

	@Test
	void myFavoritesListsOnlyMyLiveFavoritesTheNewestFirst() throws Exception {
		String first = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");
		String second = publish(validJson().replace("Pancakes", "Second"), PNG).andExpect(status().isCreated())
				.andReturn().getResponse().getHeader("Location");
		String gone = publish(validJson().replace("Pancakes", "Gone"), PNG).andExpect(status().isCreated())
				.andReturn().getResponse().getHeader("Location");
		mvc.perform(get("/api/favorites").cookie(access)).andExpect(jsonPath("$.items.length()").value(0));

		for (String location : new String[] { first, gone, second }) {
			mvc.perform(put(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		}
		User other = new User();
		other.setUsername("baker");
		other.setEmail("baker@example.com");
		other.setPasswordHash(passwordEncoder.encode("secret123"));
		other.setEnabled(true);
		users.save(other);
		Cookie otherAccess = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"baker\",\"password\":\"secret123\"}")).andReturn().getResponse()
				.getCookie("access_token");
		mvc.perform(put(first + "/favorite").with(csrf()).cookie(otherAccess)).andExpect(status().isNoContent());

		mvc.perform(get("/api/favorites").cookie(access)).andExpect(jsonPath("$.items.length()").value(3))
				.andExpect(jsonPath("$.items[0].title").value("Second")).andExpect(jsonPath("$.items[1].title").value("Gone"))
				.andExpect(jsonPath("$.items[2].title").value("Pancakes")).andExpect(jsonPath("$.items[0].mealType.name").exists())
				.andExpect(jsonPath("$.items[0].mainPhoto").exists());
		// A deleted recipe leaves the list, and unmarking removes it too.
		mvc.perform(delete(gone).with(csrf()).cookie(access)).andExpect(status().isNoContent());
		mvc.perform(delete(first + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNoContent());
		mvc.perform(get("/api/favorites").cookie(access)).andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].title").value("Second"));
		// The other user sees only their own list, and the list needs a login.
		mvc.perform(get("/api/favorites").cookie(otherAccess)).andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].title").value("Pancakes"));
		mvc.perform(get("/api/favorites")).andExpect(status().isUnauthorized());
	}

	@Test
	void favoritesNeedALoginTheCsrfTokenAndARecipeThatExists() throws Exception {
		String location = publish(validJson(), PNG).andExpect(status().isCreated()).andReturn().getResponse()
				.getHeader("Location");

		mvc.perform(put(location + "/favorite").with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(put(location + "/favorite").cookie(access)).andExpect(status().isForbidden());
		mvc.perform(put("/api/recipes/999999/favorite").with(csrf()).cookie(access)).andExpect(status().isNotFound());
		mvc.perform(delete(location).with(csrf()).cookie(access)).andExpect(status().isNoContent());
		mvc.perform(put(location + "/favorite").with(csrf()).cookie(access)).andExpect(status().isNotFound());
		assertThat(favorites.count()).isZero();
	}

	@Test
	void theCatalogListsTheNinePreparationTypes() throws Exception {
		mvc.perform(get("/api/catalog").cookie(access)).andExpect(status().isOk())
				.andExpect(jsonPath("$.preparationTypes.length()").value(9))
				.andExpect(jsonPath("$.preparationTypes[?(@.code=='BAKING')].durationRequired").value(true))
				.andExpect(jsonPath("$.preparationTypes[?(@.code=='NO_HEAT')].durationRequired").value(false))
				.andExpect(jsonPath("$.preparationTypes[?(@.code=='OTHER')].durationRequired").value(false));
	}

	@Test
	void showsABrandedIngredientsColor() throws Exception {
		publish(withIngredients("[" + line("Nutella", "100", "Gram") + "]"), PNG).andExpect(status().isCreated())
				.andExpect(jsonPath("$.ingredients[0].displayColor").value("#8B3A1A"));
	}

	@Test
	void onlyIngredientsThatAllowItCanBeLeftWithoutAQuantity() throws Exception {
		publish(withIngredients("[" + line("Wheat flour", null, "Gram") + "]"), PNG)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['ingredients[0].quantity']").value("Enter a quantity"));
		publish(withIngredients("[" + line("Salt", null, "Pinch") + "," + line("Egg", null, "Piece") + "]"), PNG)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['ingredients[1].quantity']").exists());
		assertThat(recipes.count()).isZero();
	}

	@Test
	void refusesBadQuantitiesDuplicatesAndUnknownChoices() throws Exception {
		publish(withIngredients("[" + line("Wheat flour", "0", "Gram") + "]"), PNG).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['ingredients[0].quantity']").exists());
		publish(withIngredients("[" + line("Wheat flour", "-5", "Gram") + "]"), PNG)
				.andExpect(status().isBadRequest());
		publish(withIngredients("[" + line("Wheat flour", "1.2345", "Gram") + "]"), PNG)
				.andExpect(status().isBadRequest());
		publish(withIngredients("[" + line("Milk", "1", "Liter") + "," + line("Milk", "2", "Liter") + "]"), PNG)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['ingredients[1].ingredientId']").value("Milk is already added"));
		publish(withIngredients("[{\"ingredientId\":999999,\"quantity\":1,\"unitId\":1}]"), PNG)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['ingredients[0].ingredientId']").exists());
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

	@Autowired
	private org.springframework.transaction.support.TransactionTemplate transaction;

	private java.util.List<String> recipeAllergens(Long id) {
		return transaction.execute(status -> recipes.findWithDetailsByIdAndDeletedAtIsNull(id).orElseThrow().allergens().stream()
				.map(a -> a.getName()).sorted().toList());
	}

	private void removeLine(Long id, String ingredient) {
		transaction.executeWithoutResult(status -> {
			var recipe = recipes.findWithDetailsByIdAndDeletedAtIsNull(id).orElseThrow();
			recipe.getIngredients().removeIf(line -> line.getIngredient().getName().equals(ingredient));
		});
	}

	private String withSteps(String steps) {
		return validJson().replaceFirst("}$", ",\"steps\":" + steps + "}");
	}

	private String step(String title, String text, String type, Integer seconds) {
		return "{\"title\":%s,\"text\":\"%s\",\"preparationType\":\"%s\",\"durationSeconds\":%s}".formatted(
				title == null ? "null" : "\"" + title + "\"", text, type, seconds);
	}

	private String withIngredients(String lines) {
		return validJson().replaceFirst("}$", ",\"ingredients\":" + lines + "}");
	}

	private String line(String ingredient, String quantity, String unit) {
		return "{\"ingredientId\":%d,\"quantity\":%s,\"unitId\":%d}".formatted(
				ingredients.findByNameIgnoreCase(ingredient).orElseThrow().getId(), quantity,
				units.findByNameIgnoreCase(unit).orElseThrow().getId());
	}

	private ResultActions publish(String json, byte[] photo) throws Exception {
		var request = multipart("/api/recipes").file(recipePart(json)).with(csrf()).cookie(access);
		if (photo != null) {
			request.file(photoPart(photo));
		}
		return mvc.perform(request);
	}

	/** Publishes with a cover photo and the given number of photos for each step (by index). */
	private ResultActions publishWithStepPhotos(String json, java.util.Map<Integer, Integer> photosPerStep)
			throws Exception {
		var request = multipart("/api/recipes").file(recipePart(json)).file(photoPart(PNG)).with(csrf())
				.cookie(access);
		photosPerStep.forEach((step, count) -> {
			for (int i = 0; i < count; i++) {
				request.file(new MockMultipartFile("stepPhotos[" + step + "]", "step.png", "image/png", PNG));
			}
		});
		return mvc.perform(request);
	}

	private ResultActions update(long id, String json, byte[] photo, Cookie author) throws Exception {
		var request = multipart(org.springframework.http.HttpMethod.PUT, "/api/recipes/" + id).file(recipePart(json))
				.with(csrf()).cookie(author);
		if (photo != null) {
			request.file(photoPart(photo));
		}
		return mvc.perform(request);
	}

	private String stepKeeping(String title, String text, String... photos) {
		return "{\"title\":\"%s\",\"text\":\"%s\",\"preparationType\":\"NO_HEAT\",\"durationSeconds\":null,\"keepPhotos\":[%s]}"
				.formatted(title, text, java.util.Arrays.stream(photos).map(p -> "\"" + p + "\"")
						.collect(java.util.stream.Collectors.joining(",")));
	}

	private static MockMultipartFile recipePart(String json) {
		return new MockMultipartFile("recipe", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes());
	}

	private static MockMultipartFile photoPart(byte[] bytes) {
		return new MockMultipartFile("photo", "dish.png", "image/png", bytes);
	}
}
