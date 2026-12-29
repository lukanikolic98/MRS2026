package com.whatscooking.config;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.model.Allergen;
import com.whatscooking.model.CatalogItem;
import com.whatscooking.model.DietType;
import com.whatscooking.model.DishType;
import com.whatscooking.model.Ingredient;
import com.whatscooking.model.IngredientCategory;
import com.whatscooking.model.IngredientType;
import com.whatscooking.model.MealType;
import com.whatscooking.model.MeasurementUnit;
import com.whatscooking.repository.AllergenRepository;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.DishTypeRepository;
import com.whatscooking.repository.IngredientCategoryRepository;
import com.whatscooking.repository.IngredientRepository;
import com.whatscooking.repository.MealTypeRepository;
import com.whatscooking.repository.MeasurementUnitRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Fills the catalog recipes are written with: types, categories, units, allergens and ingredients.
 * Entries that already exist are left alone, so edits survive restarts and new entries added here
 * appear at the next start.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogSeeder implements ApplicationRunner {

	private static final List<String> MEAL_TYPES = List.of("Breakfast", "Lunch", "Dinner", "Main course",
			"Appetizer", "Salad", "Dessert", "Drink");

	private static final List<String> DISH_TYPES = List.of("Soup", "Stew", "Pasta", "Pizza", "Sandwich", "Burger",
			"Risotto", "Meat dish", "Fish dish", "Vegetable dish", "Pastry", "Cake", "Torte", "Pancakes");

	private static final List<String> DIET_TYPES = List.of("Vegetarian", "Vegan", "Lenten", "Non-lenten",
			"Chrono diet", "Pescatarian");

	private static final List<String> CATEGORIES = List.of("Vegetables", "Fruit", "Meat", "Fish and seafood",
			"Dairy", "Eggs", "Grains", "Legumes", "Spices and herbs", "Nuts and seeds", "Oils and fats",
			"Sweeteners and baking", "Sauces and condiments", "Beverages");

	/** The 14 allergens that food in the EU must declare. */
	private static final List<String> ALLERGENS = List.of("Celery", "Gluten", "Crustaceans", "Eggs", "Fish", "Lupin",
			"Milk", "Molluscs", "Mustard", "Nuts", "Peanuts", "Sesame", "Soy", "Sulphites");

	private static final Map<String, String> UNITS = Map.ofEntries(
			Map.entry("Gram", "g"), Map.entry("Kilogram", "kg"), Map.entry("Milliliter", "ml"),
			Map.entry("Liter", "l"), Map.entry("Teaspoon", "tsp"), Map.entry("Tablespoon", "tbsp"),
			Map.entry("Cup", "cup"), Map.entry("Piece", "pc"), Map.entry("Slice", "slice"),
			Map.entry("Pinch", "pinch"));

	/** name | category | unit | allergens (comma separated) | display color for branded ones. */
	private static final List<String> INGREDIENTS = List.of(
			"Tomato|Vegetables|Gram||", "Onion|Vegetables|Piece||", "Garlic|Vegetables|Gram||",
			"Potato|Vegetables|Gram||", "Carrot|Vegetables|Gram||", "Bell pepper|Vegetables|Piece||",
			"Cucumber|Vegetables|Piece||", "Zucchini|Vegetables|Gram||", "Spinach|Vegetables|Gram||",
			"Mushroom|Vegetables|Gram||", "Cabbage|Vegetables|Gram||", "Eggplant|Vegetables|Gram||",
			"Celery|Vegetables|Gram|Celery|",
			"Apple|Fruit|Piece||", "Banana|Fruit|Piece||", "Lemon|Fruit|Piece||", "Orange|Fruit|Piece||",
			"Strawberry|Fruit|Gram||", "Blueberry|Fruit|Gram||",
			"Chicken breast|Meat|Gram||", "Beef|Meat|Gram||", "Pork|Meat|Gram||", "Minced meat|Meat|Gram||",
			"Bacon|Meat|Gram||",
			"Salmon|Fish and seafood|Gram|Fish|", "Tuna|Fish and seafood|Gram|Fish|",
			"Cod|Fish and seafood|Gram|Fish|", "Shrimp|Fish and seafood|Gram|Crustaceans|",
			"Mussels|Fish and seafood|Gram|Molluscs|",
			"Milk|Dairy|Milliliter|Milk|", "Butter|Dairy|Gram|Milk|", "Cheese|Dairy|Gram|Milk|",
			"Yogurt|Dairy|Gram|Milk|", "Cream|Dairy|Milliliter|Milk|", "Mozzarella|Dairy|Gram|Milk|",
			"Parmesan|Dairy|Gram|Milk|",
			"Egg|Eggs|Piece|Eggs|",
			"Wheat flour|Grains|Gram|Gluten|", "Rice|Grains|Gram||", "Pasta|Grains|Gram|Gluten|",
			"Bread|Grains|Slice|Gluten|", "Oats|Grains|Gram|Gluten|", "Cornmeal|Grains|Gram||",
			"Breadcrumbs|Grains|Gram|Gluten|", "Lupin flour|Grains|Gram|Lupin|",
			"Lentils|Legumes|Gram||", "Chickpeas|Legumes|Gram||", "Beans|Legumes|Gram||",
			"Soybeans|Legumes|Gram|Soy|", "Tofu|Legumes|Gram|Soy|",
			"Salt|Spices and herbs|Pinch||", "Black pepper|Spices and herbs|Pinch||",
			"Paprika|Spices and herbs|Teaspoon||", "Cinnamon|Spices and herbs|Teaspoon||",
			"Oregano|Spices and herbs|Teaspoon||", "Basil|Spices and herbs|Gram||",
			"Parsley|Spices and herbs|Gram||", "Mustard|Spices and herbs|Teaspoon|Mustard|",
			"Walnuts|Nuts and seeds|Gram|Nuts|", "Almonds|Nuts and seeds|Gram|Nuts|",
			"Hazelnuts|Nuts and seeds|Gram|Nuts|", "Peanuts|Nuts and seeds|Gram|Peanuts|",
			"Sesame seeds|Nuts and seeds|Gram|Sesame|",
			"Olive oil|Oils and fats|Milliliter||", "Sunflower oil|Oils and fats|Milliliter||",
			"Sugar|Sweeteners and baking|Gram||", "Honey|Sweeteners and baking|Gram||",
			"Baking powder|Sweeteners and baking|Teaspoon||", "Cocoa powder|Sweeteners and baking|Gram||",
			"Soy sauce|Sauces and condiments|Milliliter|Soy,Gluten|",
			"Vinegar|Sauces and condiments|Milliliter|Sulphites|",
			"Tomato paste|Sauces and condiments|Gram||",
			"Mayonnaise|Sauces and condiments|Gram|Eggs,Mustard|",
			"Water|Beverages|Milliliter||", "Red wine|Beverages|Milliliter|Sulphites|",
			"Coffee|Beverages|Milliliter||",
			// Branded ingredients are a specific product and have a display color.
			"Nutella|Sweeteners and baking|Gram|Nuts,Milk,Soy|#8B3A1A",
			"Barilla Spaghetti|Grains|Gram|Gluten|#1F4E9E",
			"Coca-Cola|Beverages|Milliliter||#C8102E",
			"Heinz Tomato Ketchup|Sauces and condiments|Gram||#B22222",
			"Milka Milk Chocolate|Sweeteners and baking|Gram|Milk,Nuts,Soy|#6B3FA0");

	/** Seasonings are used "to taste", so they can be added without a quantity. */
	private static final List<String> QUANTITY_OPTIONAL_CATEGORIES = List.of("Spices and herbs");

	private final MealTypeRepository mealTypes;
	private final DishTypeRepository dishTypes;
	private final DietTypeRepository dietTypes;
	private final IngredientCategoryRepository categories;
	private final AllergenRepository allergens;
	private final MeasurementUnitRepository units;
	private final IngredientRepository ingredients;

	@Override
	@Transactional
	public void run(ApplicationArguments arguments) {
		seed(mealTypes, MEAL_TYPES, MealType::new);
		seed(dishTypes, DISH_TYPES, DishType::new);
		seed(dietTypes, DIET_TYPES, DietType::new);
		seed(categories, CATEGORIES, IngredientCategory::new);
		seed(allergens, ALLERGENS, Allergen::new);
		UNITS.forEach((name, symbol) -> {
			if (units.findByNameIgnoreCase(name).isEmpty()) {
				units.save(new MeasurementUnit(name, symbol));
			}
		});
		Map<String, IngredientCategory> categoryByName = byName(categories.findAll());
		Map<String, MeasurementUnit> unitByName = byName(units.findAll());
		Map<String, Allergen> allergenByName = byName(allergens.findAll());
		int added = 0;
		for (String line : INGREDIENTS) {
			String[] part = line.split("\\|", -1);
			boolean optional = QUANTITY_OPTIONAL_CATEGORIES.contains(part[1]);
			var existing = ingredients.findByNameIgnoreCase(part[0]);
			if (existing.isPresent()) {
				// Entries seeded before this setting existed get it too.
				if (optional && !existing.get().isQuantityOptional()) {
					existing.get().setQuantityOptional(true);
				}
				continue;
			}
			Ingredient ingredient = new Ingredient();
			ingredient.setName(part[0]);
			ingredient.setQuantityOptional(optional);
			ingredient.setCategory(categoryByName.get(part[1]));
			ingredient.setUnit(unitByName.get(part[2]));
			ingredient.setAllergens(new HashSet<>(Arrays.stream(part[3].split(","))
					.filter(name -> !name.isBlank()).map(allergenByName::get).toList()));
			if (!part[4].isBlank()) {
				ingredient.setType(IngredientType.BRANDED);
				ingredient.setDisplayColor(part[4]);
			}
			ingredients.save(ingredient);
			added++;
		}
		log.info("Catalog seeded: {} ingredients added", added);
	}

	private static <T extends CatalogItem> void seed(
			JpaRepository<T, Long> repository, List<String> names,
			Function<String, T> create) {
		var existing = repository.findAll().stream().map(item -> item.getName().toLowerCase())
				.collect(Collectors.toSet());
		names.stream().filter(name -> !existing.contains(name.toLowerCase()))
				.forEach(name -> repository.save(create.apply(name)));
	}

	private static <T extends CatalogItem> Map<String, T> byName(List<T> items) {
		return items.stream().collect(Collectors.toMap(CatalogItem::getName, Function.identity()));
	}
}
