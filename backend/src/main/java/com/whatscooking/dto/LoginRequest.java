package com.whatscooking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code login} is either the username or the email. */
public record LoginRequest(
		@NotBlank(message = "Enter your username or email")
		@Size(max = 254, message = "That is too long")
		String login,

		@NotBlank(message = "Password is required")
		@Size(max = 200, message = "That is too long")
		String password) {

	public LoginRequest {
		login = login == null ? null : login.strip();
	}

	@Override
	public String toString() {
		return "LoginRequest[login=" + login + "]";
	}
}
