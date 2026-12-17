package com.whatscooking.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangePasswordRequest(
		@NotBlank(message = "Enter your current password")
		String currentPassword,

		@NotBlank(message = "Password is required")
		@Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
		String password,

		@NotBlank(message = "Repeat the password")
		String confirmPassword) {

	@AssertTrue(message = "Password is too long")
	public boolean isPasswordShortEnough() {
		return PasswordRules.fitsBcrypt(password);
	}

	@AssertTrue(message = "Passwords do not match")
	public boolean isPasswordConfirmed() {
		return password == null || confirmPassword == null || confirmPassword.isBlank()
				|| password.equals(confirmPassword);
	}

	@Override
	public String toString() {
		return "ChangePasswordRequest[]";
	}
}
