package com.whatscooking.dto;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.whatscooking.dto.CatalogResponse.Item;
import com.whatscooking.model.Recipe;

/** The basic information shown for a recipe in a list. */
public record RecipeSummary(Long id, String title, Item mealType, Item dishType, List<Item> dietTypes, int servings,
		long totalTimeSeconds, String mainPhoto, Instant createdAt) {

	public static RecipeSummary from(Recipe recipe) {
		return new RecipeSummary(recipe.getId(), recipe.getTitle(), Item.from(recipe.getMealType()),
				Item.from(recipe.getDishType()),
				recipe.getDietTypes().stream().map(Item::from).sorted(Comparator.comparing(Item::name)).toList(),
				recipe.getServings(), recipe.getTotalTimeSeconds(), recipe.getMainPhoto(), recipe.getCreatedAt());
	}
}
