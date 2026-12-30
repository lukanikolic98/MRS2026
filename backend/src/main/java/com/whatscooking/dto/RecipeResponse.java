package com.whatscooking.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.whatscooking.dto.CatalogResponse.Item;
import com.whatscooking.model.Recipe;
import com.whatscooking.model.RecipeIngredient;
import com.whatscooking.model.RecipeStep;

public record RecipeResponse(Long id, String title, String author, Item mealType, Item dishType,
		List<Item> dietTypes, int servings, long totalTimeSeconds, String mainPhoto, String region,
		List<IngredientLine> ingredients, List<Item> allergens, List<StepView> steps, String story, List<String> photos, Instant createdAt,
		/** Whether the user who asked has marked the recipe as a favorite. */
		boolean favorite) {

	public RecipeResponse withFavorite(boolean favorite) {
		return new RecipeResponse(id, title, author, mealType, dishType, dietTypes, servings, totalTimeSeconds,
				mainPhoto, region, ingredients, allergens, steps, story, photos, createdAt, favorite);
	}

	/** A step with its place in the preparation, starting at 1. */
	public record StepView(int position, String title, String text,
			CatalogResponse.PreparationTypeView preparationType, Long durationSeconds, List<String> photos) {

		static StepView from(RecipeStep step) {
			return new StepView(step.getPosition(), step.getTitle(), step.getText(),
					CatalogResponse.PreparationTypeView.from(step.getPreparationType()), step.getDurationSeconds(),
					List.copyOf(step.getPhotos()));
		}
	}

	/** Branded ingredients carry their display color. The quantity is null for "to taste". */
	public record IngredientLine(Long ingredientId, String name, String displayColor, BigDecimal quantity,
			CatalogResponse.Unit unit) {

		/** 500, 0.25 and 1.5 instead of 5E+2 or 0.250. */
		private static BigDecimal plain(BigDecimal quantity) {
			if (quantity == null) {
				return null;
			}
			BigDecimal stripped = quantity.stripTrailingZeros();
			return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
		}

		static IngredientLine from(RecipeIngredient line) {
			return new IngredientLine(line.getIngredient().getId(), line.getIngredient().getName(),
					line.getIngredient().getDisplayColor(),
					plain(line.getQuantity()),
					CatalogResponse.Unit.from(line.getUnit()));
		}
	}

	public static RecipeResponse from(Recipe recipe) {
		return new RecipeResponse(recipe.getId(), recipe.getTitle(), recipe.getAuthor().getUsername(),
				Item.from(recipe.getMealType()), Item.from(recipe.getDishType()),
				recipe.getDietTypes().stream().map(Item::from).sorted(Comparator.comparing(Item::name)).toList(),
				recipe.getServings(), recipe.getTotalTimeSeconds(), recipe.getMainPhoto(),
				recipe.getRegion() == null || recipe.getRegion().isBlank() ? null : recipe.getRegion(),
				recipe.getIngredients().stream().map(IngredientLine::from).toList(),
				recipe.allergens().stream().map(Item::from).sorted(Comparator.comparing(Item::name)).toList(),
				recipe.getSteps().stream().map(StepView::from).toList(),
				recipe.getStory() == null || recipe.getStory().isBlank() ? null : recipe.getStory(),
				List.copyOf(recipe.getPhotos()), recipe.getCreatedAt(), false);
	}
}
