package com.whatscooking.dto;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "Username is required")
		@Pattern(regexp = "^$|^[A-Za-z0-9._-]{3,30}$",
				message = "Use 3 to 30 letters, digits, dots, dashes or underscores")
		String username,

		@NotBlank(message = "Email is required")
		@Email(regexp = "^$|^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "Enter a valid email address")
		@Size(max = 254, message = "Email is too long")
		String email,

		@NotBlank(message = "Password is required")
		@Pattern(regexp = "^$|^(?=.*\\p{L})(?=.*\\d).{8,}$",
				message = "Use at least 8 characters, with a letter and a digit")
		String password,

		@NotBlank(message = "Repeat the password")
		String confirmPassword) {

	/** Surrounding spaces are dropped from the username and email, never from passwords. */
	public RegisterRequest {
		username = username == null ? null : username.strip();
		email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
	}

	/** BCrypt only accepts up to 72 bytes. */
	@AssertTrue(message = "Password is too long")
	public boolean isPasswordShortEnough() {
		return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
	}

	@AssertTrue(message = "Passwords do not match")
	public boolean isPasswordConfirmed() {
		return password == null || confirmPassword == null || confirmPassword.isBlank()
				|| password.equals(confirmPassword);
	}

	@Override
	public String toString() {
		return "RegisterRequest[username=" + username + ", email=" + email + "]";
	}
}
