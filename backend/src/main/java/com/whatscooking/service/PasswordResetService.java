package com.whatscooking.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.exception.InvalidResetTokenException;
import com.whatscooking.model.PasswordResetToken;
import com.whatscooking.model.User;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

	private final UserRepository users;
	private final PasswordResetTokenRepository resetTokens;
	private final RefreshTokenRepository refreshTokens;
	private final PasswordEncoder passwordEncoder;
	private final PasswordResetMailer mailer;

	@Value("${app.password-reset.valid-for}")
	private Duration validFor;

	/**
	 * Emails a reset link to an activated account and does nothing for any other address.
	 * A newer link replaces the older one.
	 */
	@Transactional
	public void requestReset(String email) {
		users.findByEmailIgnoreCase(email).filter(User::isEnabled).ifPresent(user -> {
			resetTokens.deleteByUser(user);
			String token = OpaqueTokens.generate();
			PasswordResetToken pending = new PasswordResetToken();
			pending.setTokenHash(OpaqueTokens.hash(token));
			pending.setUser(user);
			pending.setExpiresAt(Instant.now().plus(validFor));
			resetTokens.save(pending);
			mailer.send(user.getEmail(), user.getUsername(), token);
		});
	}

	/** Sets the new password, uses up the link and ends every session of the user. */
	@Transactional
	public void reset(String token, String newPassword) {
		String hash = OpaqueTokens.hash(token);
		User user = resetTokens.findByTokenHash(hash)
				.filter(found -> found.getExpiresAt().isAfter(Instant.now()))
				.map(PasswordResetToken::getUser)
				.filter(User::isEnabled)
				.orElseThrow(InvalidResetTokenException::new);
		if (resetTokens.deleteByTokenHash(hash) == 0) {
			throw new InvalidResetTokenException();
		}
		user.setPasswordHash(passwordEncoder.encode(newPassword));
		refreshTokens.deleteByUser(user);
	}
}
