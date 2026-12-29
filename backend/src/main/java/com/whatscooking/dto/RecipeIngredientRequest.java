package com.whatscooking.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** One ingredient line. The quantity may only be left out for ingredients that allow it. */
public record RecipeIngredientRequest(
		@NotNull(message = "Choose an ingredient")
		Long ingredientId,

		@Positive(message = "The quantity must be more than 0")
		@DecimalMax(value = "100000", message = "The quantity can be at most 100000")
		@Digits(integer = 6, fraction = 3, message = "Use at most 3 decimals")
		BigDecimal quantity,

		@NotNull(message = "Choose a unit")
		Long unitId) {
}
