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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.config.AdminAccountSeeder;
import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:admin", "app.admin.password=TestAdmin2026" })
@AutoConfigureMockMvc
class AdminTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private AdminAccountSeeder seeder;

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
	void createsOneEnabledAdministratorAndOnlyOnce() throws Exception {
		seeder.run(null);
		seeder.run(null);

		assertThat(users.findAll()).singleElement().satisfies(admin -> {
			assertThat(admin.getUsername()).isEqualTo("admin");
			assertThat(admin.getEmail()).isEqualTo("admin@whatscooking.local");
			assertThat(admin.getRole()).isEqualTo(Role.ROLE_ADMIN);
			assertThat(admin.isEnabled()).isTrue();
		});
	}

	@Test
	void theAdministratorLogsInThroughTheNormalForm() throws Exception {
		seeder.run(null);

		login("admin", "TestAdmin2026")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
		login("admin@whatscooking.local", "TestAdmin2026").andExpect(status().isOk());
		login("admin", "Admin12345").andExpect(status().isUnauthorized());
	}

	@Test
	void doesNotPromoteOrChangeAnExistingAccountWithThatUsername() throws Exception {
		User impostor = new User();
		impostor.setUsername("Admin");
		impostor.setEmail("someone@example.com");
		impostor.setPasswordHash(passwordEncoder.encode("secret123"));
		impostor.setEnabled(true);
		users.save(impostor);

		seeder.run(null);

		assertThat(users.findAll()).singleElement().satisfies(user -> {
			assertThat(user.getRole()).isEqualTo(Role.ROLE_USER);
			assertThat(passwordEncoder.matches("secret123", user.getPasswordHash())).isTrue();
		});
	}

	@Test
	void adminPathsAreForAdministratorsOnly() throws Exception {
		seeder.run(null);
		User chef = new User();
		chef.setUsername("chef");
		chef.setEmail("chef@example.com");
		chef.setPasswordHash(passwordEncoder.encode("secret123"));
		chef.setEnabled(true);
		users.save(chef);
		Cookie admin = login("admin", "TestAdmin2026").andReturn().getResponse().getCookie("access_token");
		Cookie user = login("chef", "secret123").andReturn().getResponse().getCookie("access_token");

		mvc.perform(get("/api/admin/anything")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/admin/anything").cookie(user)).andExpect(status().isForbidden());
		int asAdmin = mvc.perform(get("/api/admin/anything").cookie(admin)).andReturn().getResponse().getStatus();
		assertThat(asAdmin).isNotIn(401, 403);
	}

	@Test
	void anAdministratorFindsUsersAndGrantsTheRole() throws Exception {
		seeder.run(null);
		User chef = regularUser("chef");
		regularUser("baker");
		Cookie admin = login("admin", "TestAdmin2026").andReturn().getResponse().getCookie("access_token");

		mvc.perform(get("/api/admin/users").param("query", "CHE").cookie(admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].username").value("chef"))
				.andExpect(jsonPath("$[0].email").value("chef@example.com"))
				.andExpect(jsonPath("$[0].role").value("ROLE_USER"));
		mvc.perform(get("/api/admin/users").cookie(admin)).andExpect(jsonPath("$.length()").value(3));

		mvc.perform(post("/api/admin/users/" + chef.getId() + "/admin").with(csrf()).cookie(admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
		// Twice is fine.
		mvc.perform(post("/api/admin/users/" + chef.getId() + "/admin").with(csrf()).cookie(admin))
				.andExpect(status().isOk());

		login("chef", "secret123").andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
	}

	@Test
	void regularUsersCannotFindOrGrantAnything() throws Exception {
		User chef = regularUser("chef");
		User baker = regularUser("baker");
		Cookie user = login("chef", "secret123").andReturn().getResponse().getCookie("access_token");

		mvc.perform(get("/api/admin/users").cookie(user)).andExpect(status().isForbidden());
		mvc.perform(post("/api/admin/users/" + chef.getId() + "/admin").with(csrf()).cookie(user))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/admin/users/" + baker.getId() + "/admin").with(csrf()))
				.andExpect(status().isUnauthorized());
		assertThat(users.findById(chef.getId()).orElseThrow().getRole()).isEqualTo(Role.ROLE_USER);
	}

	@Test
	void unknownAndDeactivatedUsersCannotBeGrantedTheRole() throws Exception {
		seeder.run(null);
		User sleeper = regularUser("sleeper");
		sleeper.setEnabled(false);
		users.save(sleeper);
		Cookie admin = login("admin", "TestAdmin2026").andReturn().getResponse().getCookie("access_token");

		mvc.perform(post("/api/admin/users/999999/admin").with(csrf()).cookie(admin)).andExpect(status().isNotFound());
		mvc.perform(post("/api/admin/users/" + sleeper.getId() + "/admin").with(csrf()).cookie(admin))
				.andExpect(status().isNotFound());
		mvc.perform(get("/api/admin/users").param("query", "sleeper").cookie(admin))
				.andExpect(jsonPath("$.length()").value(0));
	}

	private User regularUser(String username) {
		User user = new User();
		user.setUsername(username);
		user.setEmail(username + "@example.com");
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(true);
		return users.save(user);
	}

	private ResultActions login(String login, String password) throws Exception {
		return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"%s\",\"password\":\"%s\"}".formatted(login, password)));
	}
}
