package com.whatscooking.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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

	/** Creates an account that is pending activation. */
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
		return UserResponse.from(users.save(user));
	}
}
