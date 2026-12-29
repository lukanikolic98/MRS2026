package com.whatscooking.dto;

import com.whatscooking.model.PreparationType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One step. Its place in the list is its place in the preparation. */
public record RecipeStepRequest(
		@Size(max = 150, message = "Use at most 150 characters")
		String title,

		@NotBlank(message = "Describe the step")
		@Size(max = 2000, message = "Use at most 2000 characters")
		String text,

		@NotNull(message = "Choose a preparation type")
		PreparationType preparationType,

		@Min(value = 1, message = "The duration must be at least 1 second")
		@Max(value = 604_800, message = "The duration can be at most 7 days")
		Long durationSeconds) {
}
