package com.whatscooking.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.exception.InvalidCredentialsException;
import com.whatscooking.exception.InvalidPasswordChangeException;
import com.whatscooking.model.User;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PasswordChangeService {

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenRepository refreshTokens;
	private final PasswordResetTokenRepository resetTokens;
	private final SessionService sessionService;

	/**
	 * Replaces the password of a user who knows the current one. Every session is ended, including
	 * this one, and a new session is returned so that the user who changed it stays logged in.
	 */
	@Transactional
	public SessionService.Session change(Long userId, String currentPassword, String newPassword) {
		User user = users.findById(userId).filter(User::isEnabled).orElseThrow(InvalidCredentialsException::new);
		if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
			throw new InvalidPasswordChangeException("currentPassword", "Current password is incorrect");
		}
		if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
			throw new InvalidPasswordChangeException("password", "Choose a password different from the current one");
		}
		user.setPasswordHash(passwordEncoder.encode(newPassword));
		refreshTokens.deleteByUser(user);
		resetTokens.deleteByUser(user);
		return sessionService.start(user);
	}
}
