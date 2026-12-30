package com.whatscooking.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Creates the predefined administrator when the system is first set up. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountSeeder implements ApplicationRunner {

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;

	@Value("${app.admin.username}")
	private String username;

	@Value("${app.admin.email}")
	private String email;

	@Value("${app.admin.password}")
	private String password;

	/**
	 * An existing account with the same username or email is left exactly as it is: its password
	 * is not reset, so changes survive restarts, and it is not promoted to administrator.
	 */
	@Override
	@Transactional
	public void run(ApplicationArguments arguments) {
		String address = email.strip().toLowerCase(Locale.ROOT);
		if (users.existsByUsernameIgnoreCase(username) || users.existsByEmailIgnoreCase(address)) {
			log.info("The predefined administrator '{}' was not created: its username or email is already in use",
					username);
			return;
		}
		User admin = new User();
		admin.setUsername(username);
		admin.setEmail(address);
		admin.setPasswordHash(passwordEncoder.encode(password));
		admin.setRole(Role.ROLE_ADMIN);
		admin.setEnabled(true);
		users.save(admin);
		log.info("Created the predefined administrator '{}'", username);
	}
}
