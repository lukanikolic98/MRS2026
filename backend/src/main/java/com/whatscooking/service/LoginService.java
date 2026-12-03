package com.whatscooking.service;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.whatscooking.dto.LoginRequest;
import com.whatscooking.dto.UserResponse;
import com.whatscooking.exception.AccountNotActivatedException;
import com.whatscooking.exception.InvalidCredentialsException;
import com.whatscooking.model.User;
import com.whatscooking.repository.UserRepository;

@Service
public class LoginService {

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final SessionService sessionService;

	/** Checked when no user matches, so that both failures take about as long. */
	private final String dummyHash;

	public LoginService(UserRepository users, PasswordEncoder passwordEncoder, SessionService sessionService) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.sessionService = sessionService;
		this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	public SessionService.Session login(LoginRequest request) {
		// Usernames cannot contain '@', so the two kinds of login never overlap.
		Optional<User> found = request.login().contains("@")
				? users.findByEmailIgnoreCase(request.login().toLowerCase(Locale.ROOT))
				: users.findByUsernameIgnoreCase(request.login());
		boolean passwordMatches = passwordEncoder.matches(request.password(),
				found.map(User::getPasswordHash).orElse(dummyHash));
		if (found.isEmpty() || !passwordMatches) {
			throw new InvalidCredentialsException();
		}
		User user = found.get();
		// Only someone who knows the password learns that the account is not activated.
		if (!user.isEnabled()) {
			throw new AccountNotActivatedException();
		}
		return sessionService.start(user);
	}

	public Optional<UserResponse> findActiveUser(Long id) {
		return users.findById(id).filter(User::isEnabled).map(UserResponse::from);
	}
}
