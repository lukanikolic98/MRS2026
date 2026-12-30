package com.whatscooking.dto;

import java.util.List;

import com.whatscooking.model.Ingredient;
import com.whatscooking.model.IngredientType;
import com.whatscooking.model.CatalogItem;
import com.whatscooking.model.MeasurementUnit;
import com.whatscooking.model.PreparationType;

/** Everything a recipe can be described with, for the pickers in the app. */
public record CatalogResponse(List<Item> mealTypes, List<Item> dishTypes, List<Item> dietTypes,
		List<Item> ingredientCategories, List<Item> allergens, List<Unit> units,
		List<IngredientView> ingredients, List<PreparationTypeView> preparationTypes) {

	/** A way to prepare a step. The duration is required for the types that use heat. */
	public record PreparationTypeView(String code, String name, boolean durationRequired) {

		public static PreparationTypeView from(PreparationType type) {
			return new PreparationTypeView(type.name(), type.label(), type.durationRequired());
		}
	}

	public record Item(Long id, String name) {

		public static Item from(CatalogItem item) {
			return new Item(item.getId(), item.getName());
		}
	}

	public record Unit(Long id, String name, String symbol) {

		public static Unit from(MeasurementUnit unit) {
			return new Unit(unit.getId(), unit.getName(), unit.getSymbol());
		}
	}

	/** Branded ingredients carry a display color. The color is null for generic ones. */
	public record IngredientView(Long id, String name, Item category, Unit unit, IngredientType type,
			String displayColor, boolean quantityOptional, List<Item> allergens) {

		public static IngredientView from(Ingredient ingredient) {
			return new IngredientView(ingredient.getId(), ingredient.getName(), Item.from(ingredient.getCategory()),
					Unit.from(ingredient.getUnit()), ingredient.getType(), ingredient.getDisplayColor(),
					ingredient.isQuantityOptional(),
					ingredient.getAllergens().stream().map(Item::from)
							.sorted(java.util.Comparator.comparing(Item::name)).toList());
		}
	}
}
