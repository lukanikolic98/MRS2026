package com.whatscooking.dto;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
		@NotBlank(message = "Email is required")
		@Email(regexp = "^$|^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "Enter a valid email address")
		@Size(max = 254, message = "Email is too long")
		String email) {

	public ForgotPasswordRequest {
		email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
	}
}
