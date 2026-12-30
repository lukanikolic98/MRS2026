package com.whatscooking.dto;

import java.nio.charset.StandardCharsets;

/** What a new password has to look like, for registering and for resetting it. */
final class PasswordRules {

	/** Empty values are left to {@code @NotBlank}, so that each problem is reported once. */
	static final String PATTERN = "^$|^(?=.*\\p{L})(?=.*\\d).{8,}$";
	static final String MESSAGE = "Use at least 8 characters, with a letter and a digit";

	private PasswordRules() {
	}

	/** BCrypt only accepts up to 72 bytes. */
	static boolean fitsBcrypt(String password) {
		return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
	}
}
