package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.UserRepository;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:registration")
@AutoConfigureMockMvc
class RegistrationTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private ActivationTokenRepository tokens;

	@MockitoBean
	private JavaMailSender mailSender;

	@BeforeEach
	void clearUsers() {
		tokens.deleteAll();
		users.deleteAll();
	}

	@Test
	void createsAPendingUserWithAHashedPassword() throws Exception {
		register(" Chef ", "Chef@Example.com", "secret123", "secret123")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.username").value("Chef"))
				.andExpect(jsonPath("$.email").value("chef@example.com"))
				.andExpect(jsonPath("$.role").value("ROLE_USER"))
				.andExpect(jsonPath("$.password").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist());

		User user = users.findByUsernameIgnoreCase("chef").orElseThrow();
		assertThat(user.getRole()).isEqualTo(Role.ROLE_USER);
		assertThat(user.isEnabled()).isFalse();
		assertThat(user.getPasswordHash()).isNotEqualTo("secret123");
		assertThat(passwordEncoder.matches("secret123", user.getPasswordHash())).isTrue();
	}

	@Test
	void rejectsTakenUsernameAndEmailIgnoringCase() throws Exception {
		register("chef", "chef@example.com", "secret123", "secret123").andExpect(status().isCreated());

		register("CHEF", "other@example.com", "secret123", "secret123")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errors.username").value("Username is already taken"))
				.andExpect(jsonPath("$.errors.email").doesNotExist());

		register("other", "CHEF@example.com", "secret123", "secret123")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errors.email").value("Email is already registered"));
	}

	@Test
	void requiresAllFields() throws Exception {
		register("", "", "", "")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.username").value("Username is required"))
				.andExpect(jsonPath("$.errors.email").value("Email is required"))
				.andExpect(jsonPath("$.errors.password").value("Password is required"))
				.andExpect(jsonPath("$.errors.confirmPassword").value("Repeat the password"));
	}

	@Test
	void rejectsInvalidValues() throws Exception {
		register("a@b", "not-an-email", "letters-only", "different")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.username").exists())
				.andExpect(jsonPath("$.errors.email").value("Enter a valid email address"))
				.andExpect(jsonPath("$.errors.password").exists())
				.andExpect(jsonPath("$.errors.confirmPassword").value("Passwords do not match"));
		register("chef", "chef@example.com", "short1", "short1").andExpect(status().isBadRequest());
		String tooLong = "a1".repeat(40);
		register("chef", "chef@example.com", tooLong, tooLong)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.password").value("Password is too long"));
		assertThat(users.count()).isZero();
	}

	private ResultActions register(String username, String email, String password, String confirmPassword)
			throws Exception {
		String body = """
				{"username":"%s","email":"%s","password":"%s","confirmPassword":"%s"}
				""".formatted(username, email, password, confirmPassword);
		return mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
