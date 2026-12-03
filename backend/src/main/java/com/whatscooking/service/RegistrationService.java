package com.whatscooking.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.dto.RegisterRequest;
import com.whatscooking.dto.UserResponse;
import com.whatscooking.exception.AlreadyTakenException;
import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RegistrationService {

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final ActivationService activationService;

	/**
	 * Creates an account that is pending activation and emails its activation link.
	 * If the email cannot be sent, no account is created.
	 */
	@Transactional
	public UserResponse register(RegisterRequest request) {
		Map<String, String> taken = new LinkedHashMap<>();
		if (users.existsByUsernameIgnoreCase(request.username())) {
			taken.put("username", "Username is already taken");
		}
		if (users.existsByEmailIgnoreCase(request.email())) {
			taken.put("email", "Email is already registered");
		}
		if (!taken.isEmpty()) {
			throw new AlreadyTakenException(taken);
		}

		User user = new User();
		user.setUsername(request.username());
		user.setEmail(request.email());
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user.setRole(Role.ROLE_USER);
		User saved = users.save(user);
		activationService.sendActivationLink(saved);
		return UserResponse.from(saved);
	}
}
