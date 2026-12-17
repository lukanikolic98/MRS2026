package com.whatscooking;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:profile")
@AutoConfigureMockMvc
class ProfileTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private RefreshTokenRepository refreshTokens;

	@Autowired
	private ActivationTokenRepository activationTokens;

	@Autowired
	private PasswordResetTokenRepository resetTokens;

	@BeforeEach
	void clear() {
		resetTokens.deleteAll();
		refreshTokens.deleteAll();
		activationTokens.deleteAll();
		users.deleteAll();
	}

	@Test
	void showsEverythingOthersCanSeeAboutTheUser() throws Exception {
		User chef = createUser("chef");
		chef.setRegion("Belgrade");
		chef.setBiography("I cook with what is in the fridge.");
		chef.setProfileImage("/images/chef.png");
		users.save(chef);

		mvc.perform(get("/api/profile/me").cookie(loginAs("chef")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("chef"))
				.andExpect(jsonPath("$.region").value("Belgrade"))
				.andExpect(jsonPath("$.biography").value("I cook with what is in the fridge."))
				.andExpect(jsonPath("$.profileImage").value("/images/chef.png"))
				.andExpect(jsonPath("$.publishedRecipes").value(0))
				.andExpect(jsonPath("$.email").doesNotExist());
	}

	@Test
	void leavesTheOptionalFieldsEmptyForANewAccount() throws Exception {
		User blank = createUser("newbie");
		blank.setBiography("   ");
		users.save(blank);

		mvc.perform(get("/api/profile/me").cookie(loginAs("newbie")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("newbie"))
				.andExpect(jsonPath("$.region").isEmpty())
				.andExpect(jsonPath("$.biography").isEmpty())
				.andExpect(jsonPath("$.profileImage").isEmpty())
				.andExpect(jsonPath("$.publishedRecipes").value(0));
	}

	@Test
	void savesTheRegionAndBiographyAndNothingElse() throws Exception {
		createUser("chef");
		Cookie access = loginAs("chef");

		save(access, "{\"region\":\"  Belgrade \",\"biography\":\"Hello\\nthere\",\"username\":\"hacker\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("chef"))
				.andExpect(jsonPath("$.region").value("Belgrade"));

		mvc.perform(get("/api/profile/me").cookie(access))
				.andExpect(jsonPath("$.username").value("chef"))
				.andExpect(jsonPath("$.region").value("Belgrade"))
				.andExpect(jsonPath("$.biography").value("Hello\nthere"));
		org.assertj.core.api.Assertions.assertThat(users.findByUsernameIgnoreCase("hacker")).isEmpty();
	}

	@Test
	void anEmptyValueClearsTheField() throws Exception {
		User chef = createUser("chef");
		chef.setRegion("Belgrade");
		chef.setBiography("Hello");
		users.save(chef);

		save(loginAs("chef"), "{\"region\":\"\",\"biography\":null}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.region").isEmpty())
				.andExpect(jsonPath("$.biography").isEmpty());
	}

	@Test
	void refusesTextThatIsTooLong() throws Exception {
		createUser("chef");
		Cookie access = loginAs("chef");

		save(access, "{\"region\":\"%s\",\"biography\":\"ok\"}".formatted("a".repeat(101)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.region").exists());
		save(access, "{\"region\":\"ok\",\"biography\":\"%s\"}".formatted("a".repeat(1001)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.biography").exists());
	}

	@Test
	void savingNeedsALoginAndTheCsrfToken() throws Exception {
		createUser("chef");
		Cookie access = loginAs("chef");

		mvc.perform(put("/api/profile/me").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnauthorized());
		mvc.perform(put("/api/profile/me").cookie(access).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void showsAnotherUsersPublicProfile() throws Exception {
		User baker = createUser("baker");
		baker.setRegion("Paris");
		baker.setBiography("Bread.");
		users.save(baker);
		createUser("chef");

		mvc.perform(get("/api/profile/Baker").cookie(loginAs("chef")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("baker"))
				.andExpect(jsonPath("$.region").value("Paris"))
				.andExpect(jsonPath("$.biography").value("Bread."))
				.andExpect(jsonPath("$.email").doesNotExist());
	}

	@Test
	void hidesUnknownAndDisabledUsers() throws Exception {
		User sleeper = createUser("sleeper");
		sleeper.setEnabled(false);
		users.save(sleeper);
		createUser("chef");
		Cookie access = loginAs("chef");

		mvc.perform(get("/api/profile/nobody").cookie(access)).andExpect(status().isNotFound());
		mvc.perform(get("/api/profile/sleeper").cookie(access)).andExpect(status().isNotFound());
	}

	@Test
	void otherProfilesNeedALogin() throws Exception {
		createUser("baker");

		mvc.perform(get("/api/profile/baker")).andExpect(status().isUnauthorized());
	}

	@Test
	void needsALogin() throws Exception {
		mvc.perform(get("/api/profile/me")).andExpect(status().isUnauthorized());
	}

	private org.springframework.test.web.servlet.ResultActions save(Cookie access, String body) throws Exception {
		return mvc.perform(put("/api/profile/me").with(csrf()).cookie(access)
				.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private User createUser(String username) {
		User user = new User();
		user.setUsername(username);
		user.setEmail(username + "@example.com");
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(true);
		return users.save(user);
	}

	private Cookie loginAs(String username) throws Exception {
		return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"%s\",\"password\":\"secret123\"}".formatted(username)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getCookie("access_token");
	}
}
