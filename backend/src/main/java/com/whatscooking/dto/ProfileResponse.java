package com.whatscooking.dto;

import com.whatscooking.model.User;

/** What others see about a user, so it holds no email address. */
public record ProfileResponse(String username, String profileImage, String region, String biography,
		long publishedRecipes) {

	public static ProfileResponse from(User user, long publishedRecipes) {
		return new ProfileResponse(user.getUsername(), blankToNull(user.getProfileImage()),
				blankToNull(user.getRegion()), blankToNull(user.getBiography()), publishedRecipes);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}
}
