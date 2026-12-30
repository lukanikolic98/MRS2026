package com.whatscooking.service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sends in the background, so that asking for a reset takes the same time whether or not the
 * address is registered, and a failure to send cannot reveal that it is.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetMailer {

	private final JavaMailSender mailSender;

	@Value("${app.frontend-url}")
	private String frontendUrl;

	@Value("${app.mail.from}")
	private String from;

	@Value("${app.password-reset.valid-for}")
	private Duration validFor;

	@Async
	public void send(String to, String username, String token) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(to);
		message.setSubject("Reset your whatscooking password");
		message.setText("""
				Hi %s,

				Choose a new password by opening this link:
				%s/reset-password?token=%s

				The link works once and expires in %s.
				If you didn't ask for this, you can ignore this email and your password stays as it is.
				""".formatted(username, frontendUrl, token, describe(validFor)));
		try {
			mailSender.send(message);
		}
		catch (MailException exception) {
			log.error("Could not send the password reset email", exception);
		}
	}

	private static String describe(Duration duration) {
		return duration.toHours() >= 1 ? duration.toHours() + " hour(s)" : duration.toMinutes() + " minutes";
	}
}
