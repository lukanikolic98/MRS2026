package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:changepassword")
@AutoConfigureMockMvc
class ChangePasswordTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private RefreshTokenRepository refreshTokens;

	@Autowired
	private ActivationTokenRepository activationTokens;

	@Autowired
	private PasswordResetTokenRepository resetTokens;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@BeforeEach
	void createUser() {
		resetTokens.deleteAll();
		refreshTokens.deleteAll();
		activationTokens.deleteAll();
		users.deleteAll();
		User user = new User();
		user.setUsername("chef");
		user.setEmail("chef@example.com");
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(true);
		users.save(user);
	}

	@Test
	void changesThePasswordOnlyForSomeoneWhoKnowsTheCurrentOne() throws Exception {
		Cookie access = login("secret123").getCookie("access_token");

		change(access, "wrongpass1", "newsecret456", "newsecret456")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.currentPassword").exists());

		login("secret123");
	}

	@Test
	void afterTheChangeOnlyTheNewPasswordWorksAndTheUserStaysLoggedIn() throws Exception {
		MockHttpServletResponse first = login("secret123");
		login("secret123");
		assertThat(refreshTokens.count()).isEqualTo(2);

		MockHttpServletResponse changed = change(first.getCookie("access_token"), "secret123", "newsecret456",
				"newsecret456").andExpect(status().isNoContent()).andReturn().getResponse();

		mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"chef\",\"password\":\"secret123\"}")).andExpect(status().isUnauthorized());
		login("newsecret456");
		mvc.perform(get("/api/auth/me").cookie(changed.getCookie("access_token"))).andExpect(status().isOk());
		assertThat(changed.getCookie("refresh_token")).isNotNull();
		// The new session of this change and the one just made by logging in; the old ones are gone.
		assertThat(refreshTokens.count()).isEqualTo(2);
	}

	@Test
	void refusesWeakMismatchedAndUnchangedPasswords() throws Exception {
		Cookie access = login("secret123").getCookie("access_token");

		change(access, "secret123", "short", "short")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.password").exists());
		change(access, "secret123", "newsecret456", "different789")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.confirmPassword").exists());
		change(access, "secret123", "secret123", "secret123")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.password").exists());
		change(access, "", "newsecret456", "newsecret456")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.currentPassword").exists());
	}

	@Test
	void needsALoginAndTheCsrfToken() throws Exception {
		Cookie access = login("secret123").getCookie("access_token");
		String body = "{\"currentPassword\":\"secret123\",\"password\":\"newsecret456\",\"confirmPassword\":\"newsecret456\"}";

		mvc.perform(post("/api/auth/change-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content(body)).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/change-password").cookie(access).contentType(MediaType.APPLICATION_JSON)
				.content(body)).andExpect(status().isForbidden());
	}

	private MockHttpServletResponse login(String password) throws Exception {
		return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"chef\",\"password\":\"%s\"}".formatted(password)))
				.andExpect(status().isOk()).andReturn().getResponse();
	}

	private ResultActions change(Cookie access, String current, String password, String confirmation)
			throws Exception {
		return mvc.perform(post("/api/auth/change-password").with(csrf()).cookie(access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"%s\",\"password\":\"%s\",\"confirmPassword\":\"%s\"}"
						.formatted(current, password, confirmation)));
	}
}
