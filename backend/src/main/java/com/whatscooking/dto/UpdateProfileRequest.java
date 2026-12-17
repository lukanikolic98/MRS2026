package com.whatscooking.dto;

import jakarta.validation.constraints.Size;

/** Both fields are optional; an empty one clears the value. */
public record UpdateProfileRequest(
		@Size(max = 100, message = "Use at most 100 characters")
		String region,

		@Size(max = 1000, message = "Use at most 1000 characters")
		String biography) {
}
