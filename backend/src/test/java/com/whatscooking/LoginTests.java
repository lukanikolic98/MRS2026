package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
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
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:login")
@AutoConfigureMockMvc
class LoginTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private ActivationTokenRepository tokens;

	@Autowired
	private com.whatscooking.repository.RefreshTokenRepository refreshTokens;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@BeforeEach
	void createUsers() {
		refreshTokens.deleteAll();
		tokens.deleteAll();
		users.deleteAll();
		save("chef", "chef@example.com", true);
		save("pending", "pending@example.com", false);
	}

	@Test
	void logsInWithTheUsernameAndSetsAnHttpOnlyCookie() throws Exception {
		login("Chef", "secret123")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("chef"))
				.andExpect(jsonPath("$.accessToken").doesNotExist())
				.andExpect(cookie().httpOnly("access_token", true))
				.andExpect(cookie().path("access_token", "/api"))
				.andExpect(cookie().sameSite("access_token", "Strict"))
				.andExpect(cookie().maxAge("access_token", 900));
	}

	@Test
	void logsInWithTheEmailIgnoringCase() throws Exception {
		login(" CHEF@example.com ", "secret123").andExpect(status().isOk());
	}

	@Test
	void answersTheSameForAWrongPasswordAndAnUnknownUser() throws Exception {
		String wrongPassword = body(login("chef", "wrong-pass1"));
		String unknownUser = body(login("nobody", "secret123"));
		String unknownEmail = body(login("nobody@example.com", "secret123"));

		assertThat(wrongPassword).contains("Incorrect username, email or password");
		assertThat(unknownUser).isEqualTo(wrongPassword);
		assertThat(unknownEmail).isEqualTo(wrongPassword);
		login("chef", "a1".repeat(60)).andExpect(status().isUnauthorized());
	}

	@Test
	void refusesAnAccountThatIsNotActivated() throws Exception {
		login("pending", "secret123")
				.andExpect(status().isForbidden())
				.andExpect(cookie().doesNotExist("access_token"));
		login("pending", "wrong-pass1").andExpect(status().isUnauthorized());
	}

	@Test
	void recognisesTheUserFromTheCookie() throws Exception {
		Cookie token = login("chef", "secret123").andReturn().getResponse().getCookie("access_token");

		mvc.perform(get("/api/auth/me").cookie(token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("chef"));
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/me").cookie(new Cookie("access_token", token.getValue() + "x")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void logsOutByClearingTheCookie() throws Exception {
		mvc.perform(post("/api/auth/logout").with(csrf()))
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge("access_token", 0));
	}

	@Test
	void requiresTheCsrfTokenEvenWithAValidCookie() throws Exception {
		Cookie token = login("chef", "secret123").andReturn().getResponse().getCookie("access_token");

		mvc.perform(post("/api/auth/logout").cookie(token)).andExpect(status().isForbidden());
	}

	private void save(String username, String email, boolean enabled) {
		User user = new User();
		user.setUsername(username);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(enabled);
		users.save(user);
	}

	private ResultActions login(String login, String password) throws Exception {
		return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"%s\",\"password\":\"%s\"}".formatted(login, password)));
	}

	private String body(ResultActions result) throws Exception {
		return result.andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
	}
}
