package com.whatscooking.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The basic data of a recipe. The cover photo travels next to it as a file. */
public record CreateRecipeRequest(
		@NotBlank(message = "Enter a title")
		@Size(max = 150, message = "Use at most 150 characters")
		String title,

		@NotNull(message = "Choose a meal type")
		Long mealTypeId,

		@NotNull(message = "Choose a dish type")
		Long dishTypeId,

		@NotEmpty(message = "Choose at least one diet type")
		List<Long> dietTypeIds,

		@NotNull(message = "Enter the number of servings")
		@Min(value = 1, message = "Use at least 1 serving")
		@Max(value = 100, message = "Use at most 100 servings")
		Integer servings,

		@NotNull(message = "Enter the total time")
		@Min(value = 60, message = "The total time must be at least 1 minute")
		@Max(value = 2_592_000, message = "The total time can be at most 30 days")
		Long totalTimeSeconds,

		/** Optional. Each ingredient can appear only once. */
		List<@Valid RecipeIngredientRequest> ingredients,

		/** Optional. The order of the list is the order of the preparation. */
		List<@Valid RecipeStepRequest> steps,

		/** Optional. */
		@Size(max = 5000, message = "Use at most 5000 characters")
		String story,

		/**
		 * Only when editing. The additional photos the recipe has now that stay. The ones that are not
		 * listed are removed. New photos travel next to the data as files.
		 */
		List<String> keepPhotos) {
}
