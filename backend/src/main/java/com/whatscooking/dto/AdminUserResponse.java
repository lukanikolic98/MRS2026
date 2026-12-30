package com.whatscooking.dto;

import com.whatscooking.model.Role;
import com.whatscooking.model.User;

/** A user as administrators see them, with the email address they need to tell people apart. */
public record AdminUserResponse(Long id, String username, String email, Role role) {

	public static AdminUserResponse from(User user) {
		return new AdminUserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole());
	}
}
