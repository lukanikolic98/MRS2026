package com.whatscooking.dto;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.whatscooking.dto.CatalogResponse.Item;
import com.whatscooking.model.Recipe;

public record RecipeResponse(Long id, String title, String author, Item mealType, Item dishType,
		List<Item> dietTypes, int servings, long totalTimeSeconds, String mainPhoto, String region,
		Instant createdAt) {

	public static RecipeResponse from(Recipe recipe) {
		return new RecipeResponse(recipe.getId(), recipe.getTitle(), recipe.getAuthor().getUsername(),
				Item.from(recipe.getMealType()), Item.from(recipe.getDishType()),
				recipe.getDietTypes().stream().map(Item::from).sorted(Comparator.comparing(Item::name)).toList(),
				recipe.getServings(), recipe.getTotalTimeSeconds(), recipe.getMainPhoto(),
				recipe.getRegion() == null || recipe.getRegion().isBlank() ? null : recipe.getRegion(),
				recipe.getCreatedAt());
	}
}
