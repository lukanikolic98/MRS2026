package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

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

import com.whatscooking.model.RefreshToken;
import com.whatscooking.model.User;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:session")
@AutoConfigureMockMvc
class SessionTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private RefreshTokenRepository refreshTokens;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@BeforeEach
	void createUser() {
		refreshTokens.deleteAll();
		users.deleteAll();
		User user = new User();
		user.setUsername("chef");
		user.setEmail("chef@example.com");
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(true);
		users.save(user);
	}

	@Test
	void loginSetsALongLivedRefreshCookieAndStoresOnlyItsHash() throws Exception {
		MockHttpServletResponse response = login();
		Cookie refresh = response.getCookie("refresh_token");

		assertThat(refresh.isHttpOnly()).isTrue();
		assertThat(refresh.getPath()).isEqualTo("/api/auth");
		assertThat(refresh.getMaxAge()).isEqualTo(30 * 24 * 3600);
		assertThat(refresh.getAttribute("SameSite")).isEqualTo("Strict");
		assertThat(refreshTokens.findAll()).singleElement()
				.extracting(RefreshToken::getTokenHash)
				.isNotEqualTo(refresh.getValue());
	}

	@Test
	void refreshingIssuesNewTokensAndUsesUpTheOldOne() throws Exception {
		Cookie old = login().getCookie("refresh_token");

		MockHttpServletResponse response = refresh(old)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("chef"))
				.andReturn()
				.getResponse();

		Cookie next = response.getCookie("refresh_token");
		assertThat(next.getValue()).isNotEqualTo(old.getValue());
		mvc.perform(get("/api/auth/me").cookie(response.getCookie("access_token"))).andExpect(status().isOk());
		refresh(old).andExpect(status().isUnauthorized());
		refresh(next).andExpect(status().isOk());
		assertThat(refreshTokens.count()).isOne();
	}

	@Test
	void refusesMissingUnknownAndExpiredTokens() throws Exception {
		mvc.perform(post("/api/auth/refresh").with(csrf())).andExpect(status().isUnauthorized());
		refresh(new Cookie("refresh_token", "nonsense")).andExpect(status().isUnauthorized());

		Cookie token = login().getCookie("refresh_token");
		RefreshToken stored = refreshTokens.findAll().get(0);
		stored.setExpiresAt(Instant.now().minusSeconds(1));
		refreshTokens.save(stored);
		refresh(token).andExpect(status().isUnauthorized());
	}

	@Test
	void refusesADisabledUser() throws Exception {
		Cookie token = login().getCookie("refresh_token");
		User user = users.findByUsernameIgnoreCase("chef").orElseThrow();
		user.setEnabled(false);
		users.save(user);

		refresh(token).andExpect(status().isUnauthorized());
	}

	@Test
	void refreshNeedsTheCsrfToken() throws Exception {
		Cookie token = login().getCookie("refresh_token");

		mvc.perform(post("/api/auth/refresh").cookie(token)).andExpect(status().isForbidden());
	}

	@Test
	void loggingOutEndsTheSession() throws Exception {
		Cookie token = login().getCookie("refresh_token");

		mvc.perform(post("/api/auth/logout").with(csrf()).cookie(token))
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge("access_token", 0))
				.andExpect(cookie().path("access_token", "/api"))
				.andExpect(cookie().maxAge("refresh_token", 0))
				.andExpect(cookie().path("refresh_token", "/api/auth"));

		assertThat(refreshTokens.count()).isZero();
		refresh(token).andExpect(status().isUnauthorized());
	}

	private MockHttpServletResponse login() throws Exception {
		return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"chef\",\"password\":\"secret123\"}"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse();
	}

	private ResultActions refresh(Cookie token) throws Exception {
		return mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(token));
	}
}
