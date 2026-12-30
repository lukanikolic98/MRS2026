package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.PasswordResetToken;
import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:reset")
@AutoConfigureMockMvc
class PasswordResetTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordResetTokenRepository resetTokens;

	@Autowired
	private RefreshTokenRepository refreshTokens;

	@Autowired
	private ActivationTokenRepository activationTokens;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private JavaMailSender mailSender;

	@BeforeEach
	void createUser() {
		resetTokens.deleteAll();
		refreshTokens.deleteAll();
		activationTokens.deleteAll();
		users.deleteAll();
		createUser("chef", "chef@example.com", true);
	}

	@Test
	void emailsALinkToAnActivatedAccountAndStoresOnlyItsHash() throws Exception {
		forgot("Chef@Example.com").andExpect(status().isNoContent());

		String token = tokenInMail();
		assertThat(resetTokens.findAll()).singleElement()
				.extracting(PasswordResetToken::getTokenHash)
				.isNotEqualTo(token);
	}

	@Test
	void answersTheSameForUnknownAndNotActivatedAddressesAndSendsNothing() throws Exception {
		createUser("newbie", "newbie@example.com", false);

		forgot("nobody@example.com").andExpect(status().isNoContent());
		forgot("newbie@example.com").andExpect(status().isNoContent());

		verify(mailSender, after(500).never()).send(any(SimpleMailMessage.class));
		assertThat(resetTokens.count()).isZero();
	}

	@Test
	void stillAnswersNormallyWhenTheEmailCannotBeSent() throws Exception {
		org.mockito.Mockito.doThrow(new MailSendException("down")).when(mailSender).send(any(SimpleMailMessage.class));

		forgot("chef@example.com").andExpect(status().isNoContent());
	}

	@Test
	void setsANewPasswordOnceAndEndsAllSessions() throws Exception {
		login("secret123").andExpect(status().isOk());
		assertThat(refreshTokens.count()).isOne();
		forgot("chef@example.com");
		String token = tokenInMail();

		reset(token, "newsecret456", "newsecret456").andExpect(status().isNoContent());

		login("secret123").andExpect(status().isUnauthorized());
		login("newsecret456").andExpect(status().isOk());
		assertThat(refreshTokens.count()).isOne();
		reset(token, "another789x", "another789x")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.token").exists());
	}

	@Test
	void aNewerLinkReplacesTheOlderOne() throws Exception {
		forgot("chef@example.com");
		String first = tokenInMail();
		org.mockito.Mockito.clearInvocations(mailSender);
		forgot("chef@example.com");
		String second = tokenInMail();

		reset(first, "newsecret456", "newsecret456").andExpect(status().isBadRequest());
		reset(second, "newsecret456", "newsecret456").andExpect(status().isNoContent());
	}

	@Test
	void aWeakOrMismatchedPasswordIsRefusedAndTheLinkStillWorks() throws Exception {
		forgot("chef@example.com");
		String token = tokenInMail();

		reset(token, "short", "short")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.password").exists());
		reset(token, "newsecret456", "different789")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.confirmPassword").exists());

		login("secret123").andExpect(status().isOk());
		reset(token, "newsecret456", "newsecret456").andExpect(status().isNoContent());
	}

	@Test
	void refusesExpiredUnknownAndMissingLinks() throws Exception {
		forgot("chef@example.com");
		String token = tokenInMail();
		PasswordResetToken pending = resetTokens.findAll().get(0);
		pending.setExpiresAt(Instant.now().minusSeconds(1));
		resetTokens.save(pending);

		reset(token, "newsecret456", "newsecret456").andExpect(status().isBadRequest());
		reset("nonsense", "newsecret456", "newsecret456").andExpect(status().isBadRequest());
		reset("", "newsecret456", "newsecret456").andExpect(status().isBadRequest());
		login("secret123").andExpect(status().isOk());
	}

	@Test
	void anActivationLinkIsNotAResetLink() throws Exception {
		reset("anything", "newsecret456", "newsecret456").andExpect(status().isBadRequest());
		assertThat(activationTokens.count()).isZero();
	}

	@Test
	void bothEndpointsNeedTheCsrfToken() throws Exception {
		mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"chef@example.com\"}")).andExpect(status().isForbidden());
		mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"x\",\"password\":\"newsecret456\",\"confirmPassword\":\"newsecret456\"}"))
				.andExpect(status().isForbidden());
		verify(mailSender, never()).send(any(SimpleMailMessage.class));
	}

	private void createUser(String username, String email, boolean enabled) {
		User user = new User();
		user.setUsername(username);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(enabled);
		users.save(user);
	}

	private String tokenInMail() {
		ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender, timeout(3000)).send(mail.capture());
		Matcher link = Pattern.compile("http://localhost:4200/reset-password\\?token=([A-Za-z0-9_-]+)")
				.matcher(mail.getValue().getText());
		assertThat(link.find()).isTrue();
		return link.group(1);
	}

	private ResultActions forgot(String email) throws Exception {
		return json("/api/auth/forgot-password", "{\"email\":\"%s\"}".formatted(email));
	}

	private ResultActions reset(String token, String password, String confirmation) throws Exception {
		return json("/api/auth/reset-password",
				"{\"token\":\"%s\",\"password\":\"%s\",\"confirmPassword\":\"%s\"}".formatted(token, password, confirmation));
	}

	private ResultActions login(String password) throws Exception {
		return json("/api/auth/login", "{\"login\":\"chef\",\"password\":\"%s\"}".formatted(password));
	}

	private ResultActions json(String path, String body) throws Exception {
		return mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
