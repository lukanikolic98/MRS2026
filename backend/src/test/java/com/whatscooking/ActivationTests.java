package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.ActivationToken;
import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.UserRepository;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:activation")
@AutoConfigureMockMvc
class ActivationTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private ActivationTokenRepository tokens;

	@MockitoBean
	private JavaMailSender mailSender;

	@BeforeEach
	void clear() {
		tokens.deleteAll();
		users.deleteAll();
	}

	@Test
	void emailsALinkThatActivatesTheAccountOnce() throws Exception {
		register().andExpect(status().isCreated());
		ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(mail.capture());
		assertThat(mail.getValue().getTo()).containsExactly("chef@example.com");
		String token = tokenIn(mail.getValue());
		assertThat(tokens.findAll()).extracting(ActivationToken::getTokenHash).doesNotContain(token);
		assertThat(user().isEnabled()).isFalse();

		activate(token).andExpect(status().isNoContent());

		assertThat(user().isEnabled()).isTrue();
		assertThat(user().getRole()).isEqualTo(Role.ROLE_USER);
		activate(token)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.token").exists());
	}

	@Test
	void rejectsAnExpiredLink() throws Exception {
		register().andExpect(status().isCreated());
		ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(mail.capture());
		ActivationToken pending = tokens.findAll().get(0);
		pending.setExpiresAt(Instant.now().minusSeconds(1));
		tokens.save(pending);

		activate(tokenIn(mail.getValue())).andExpect(status().isBadRequest());
		assertThat(user().isEnabled()).isFalse();
	}

	@Test
	void rejectsUnknownAndMissingTokens() throws Exception {
		activate("nonsense").andExpect(status().isBadRequest());
		activate("").andExpect(status().isBadRequest());
	}

	@Test
	void createsNoAccountWhenTheEmailCannotBeSent() throws Exception {
		doThrow(new MailSendException("down")).when(mailSender).send(any(SimpleMailMessage.class));

		register()
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.errors.form").exists());

		assertThat(users.count()).isZero();
		assertThat(tokens.count()).isZero();
	}

	private User user() {
		return users.findByUsernameIgnoreCase("chef").orElseThrow();
	}

	private static String tokenIn(SimpleMailMessage message) {
		Matcher link = Pattern.compile("http://localhost:4200/activate\\?token=([A-Za-z0-9_-]+)")
				.matcher(message.getText());
		assertThat(link.find()).isTrue();
		return link.group(1);
	}

	private ResultActions register() throws Exception {
		return json("/api/auth/register", """
				{"username":"chef","email":"chef@example.com","password":"secret123","confirmPassword":"secret123"}
				""");
	}

	private ResultActions activate(String token) throws Exception {
		return json("/api/auth/activate", "{\"token\":\"%s\"}".formatted(token));
	}

	private ResultActions json(String path, String body) throws Exception {
		return mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
