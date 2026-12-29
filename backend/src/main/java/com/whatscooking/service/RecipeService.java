package com.whatscooking.service;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.whatscooking.dto.CreateRecipeRequest;
import com.whatscooking.dto.RecipeIngredientRequest;
import com.whatscooking.dto.RecipeResponse;
import com.whatscooking.exception.InvalidCredentialsException;
import com.whatscooking.exception.InvalidImageException;
import com.whatscooking.exception.InvalidInputException;
import com.whatscooking.model.DietType;
import com.whatscooking.model.Ingredient;
import com.whatscooking.model.Recipe;
import com.whatscooking.model.RecipeIngredient;
import com.whatscooking.model.User;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.DishTypeRepository;
import com.whatscooking.repository.IngredientRepository;
import com.whatscooking.repository.MealTypeRepository;
import com.whatscooking.repository.MeasurementUnitRepository;
import com.whatscooking.repository.RecipeRepository;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RecipeService {

	private final RecipeRepository recipes;
	private final UserRepository users;
	private final MealTypeRepository mealTypes;
	private final DishTypeRepository dishTypes;
	private final DietTypeRepository dietTypes;
	private final IngredientRepository ingredients;
	private final MeasurementUnitRepository units;
	private final ProfileImageStorage imageStorage;

	/**
	 * Publishes a recipe. The author's region as it is now is saved with it, so a later change of
	 * the profile does not touch recipes that are already published.
	 */
	@Transactional
	public RecipeResponse create(Long authorId, CreateRecipeRequest request, MultipartFile photo) {
		User author = users.findById(authorId).filter(User::isEnabled).orElseThrow(InvalidCredentialsException::new);
		Recipe recipe = new Recipe();
		recipe.setAuthor(author);
		recipe.setTitle(request.title().strip());
		recipe.setMealType(mealTypes.findById(request.mealTypeId())
				.orElseThrow(() -> new InvalidInputException("mealTypeId", "Choose a meal type")));
		recipe.setDishType(dishTypes.findById(request.dishTypeId())
				.orElseThrow(() -> new InvalidInputException("dishTypeId", "Choose a dish type")));
		recipe.setDietTypes(dietTypesOf(request.dietTypeIds()));
		recipe.setServings(request.servings());
		recipe.setTotalTimeSeconds(request.totalTimeSeconds());
		recipe.setRegion(author.getRegion() == null || author.getRegion().isBlank() ? null : author.getRegion().strip());
		addIngredients(recipe, request.ingredients());
		if (photo == null || photo.isEmpty()) {
			throw new InvalidInputException("photo", "Choose a photo");
		}
		// The photo is stored last, after everything else is known to be valid.
		String stored;
		try {
			stored = imageStorage.store(photo);
		}
		catch (InvalidImageException exception) {
			throw new InvalidInputException("photo", exception.getMessage());
		}
		recipe.setMainPhoto(imageStorage.urlOf(stored));
		try {
			return RecipeResponse.from(recipes.save(recipe));
		}
		catch (RuntimeException exception) {
			imageStorage.delete(recipe.getMainPhoto());
			throw exception;
		}
	}

	@Transactional(readOnly = true)
	public Optional<RecipeResponse> find(Long id) {
		return recipes.findWithDetailsById(id).map(RecipeResponse::from);
	}

	private void addIngredients(Recipe recipe, List<RecipeIngredientRequest> lines) {
		Set<Long> seen = new HashSet<>();
		for (int i = 0; i < (lines == null ? 0 : lines.size()); i++) {
			RecipeIngredientRequest line = lines.get(i);
			String at = "ingredients[" + i + "].";
			Ingredient ingredient = ingredients.findById(line.ingredientId())
					.orElseThrow(() -> new InvalidInputException(at + "ingredientId", "Choose an ingredient"));
			if (!seen.add(ingredient.getId())) {
				throw new InvalidInputException(at + "ingredientId", ingredient.getName() + " is already added");
			}
			if (line.quantity() == null && !ingredient.isQuantityOptional()) {
				throw new InvalidInputException(at + "quantity", "Enter a quantity");
			}
			RecipeIngredient entry = new RecipeIngredient();
			entry.setRecipe(recipe);
			entry.setIngredient(ingredient);
			entry.setQuantity(line.quantity());
			entry.setUnit(units.findById(line.unitId())
					.orElseThrow(() -> new InvalidInputException(at + "unitId", "Choose a unit")));
			recipe.getIngredients().add(entry);
		}
	}

	private Set<DietType> dietTypesOf(List<Long> ids) {
		Set<DietType> found = new LinkedHashSet<>();
		for (Long id : new LinkedHashSet<>(ids)) {
			found.add(dietTypes.findById(id)
					.orElseThrow(() -> new InvalidInputException("dietTypeIds", "Choose at least one diet type")));
		}
		return found;
	}
}
