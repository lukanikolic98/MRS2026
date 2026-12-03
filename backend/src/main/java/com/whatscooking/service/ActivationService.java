package com.whatscooking.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.exception.InvalidActivationTokenException;
import com.whatscooking.model.ActivationToken;
import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ActivationService {

	private final ActivationTokenRepository tokens;
	private final JavaMailSender mailSender;

	@Value("${app.frontend-url}")
	private String frontendUrl;

	@Value("${app.mail.from}")
	private String from;

	@Value("${app.activation.valid-for}")
	private Duration validFor;

	@Transactional
	public void sendActivationLink(User user) {
		String token = OpaqueTokens.generate();

		ActivationToken pending = new ActivationToken();
		pending.setTokenHash(OpaqueTokens.hash(token));
		pending.setUser(user);
		pending.setExpiresAt(Instant.now().plus(validFor));
		tokens.save(pending);

		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(user.getEmail());
		message.setSubject("Activate your whatscooking account");
		message.setText("""
				Hi %s,

				Confirm your account by opening this link:
				%s/activate?token=%s

				The link works once and expires in %d hours.
				If you didn't sign up, you can ignore this email.
				""".formatted(user.getUsername(), frontendUrl, token, validFor.toHours()));
		mailSender.send(message);
	}

	/** Makes the account active with the USER role and uses up the token. */
	@Transactional
	public void activate(String token) {
		ActivationToken pending = tokens.findByTokenHash(OpaqueTokens.hash(token))
				.filter(found -> found.getExpiresAt().isAfter(Instant.now()))
				.orElseThrow(InvalidActivationTokenException::new);
		User user = pending.getUser();
		user.setEnabled(true);
		user.setRole(Role.ROLE_USER);
		tokens.delete(pending);
	}
}
