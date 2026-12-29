package com.whatscooking.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.whatscooking.dto.CreateRecipeRequest;
import com.whatscooking.dto.RecipeIngredientRequest;
import com.whatscooking.dto.RecipeResponse;
import com.whatscooking.dto.RecipeSummary;
import com.whatscooking.dto.RecipeStepRequest;
import com.whatscooking.exception.InvalidCredentialsException;
import com.whatscooking.exception.InvalidImageException;
import com.whatscooking.exception.InvalidInputException;
import com.whatscooking.model.DietType;
import com.whatscooking.model.Ingredient;
import com.whatscooking.model.Recipe;
import com.whatscooking.model.RecipeIngredient;
import com.whatscooking.model.RecipeStep;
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
	private static final long MAX_TOTAL_SECONDS = 2_592_000;
	private static final int MAX_STEP_PHOTOS = 10;
	private static final int MAX_EXTRA_PHOTOS = 10;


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
	public RecipeResponse create(Long authorId, CreateRecipeRequest request, MultipartFile photo,
			List<MultipartFile> extraPhotos, Map<Integer, List<MultipartFile>> stepPhotos) {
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
		addSteps(recipe, request.steps());
		// Once the steps have times, the total time is their sum and the sent value is ignored.
		long stepsTotal = recipe.getSteps().stream().map(RecipeStep::getDurationSeconds)
				.filter(java.util.Objects::nonNull).mapToLong(Long::longValue).sum();
		if (stepsTotal > MAX_TOTAL_SECONDS) {
			throw new InvalidInputException("totalTimeSeconds", "The steps add up to more than 30 days");
		}
		if (stepsTotal > 0) {
			recipe.setTotalTimeSeconds(stepsTotal);
		}
		if (photo == null || photo.isEmpty()) {
			throw new InvalidInputException("photo", "Choose a cover photo");
		}
		Map<Integer, List<MultipartFile>> photosOfSteps = stepPhotos == null ? Map.of() : stepPhotos;
		recipe.setStory(request.story() == null || request.story().isBlank() ? null : request.story().strip());
		List<MultipartFile> extras = (extraPhotos == null ? List.<MultipartFile>of() : extraPhotos).stream()
				.filter(file -> !file.isEmpty()).toList();
		if (extras.size() > MAX_EXTRA_PHOTOS) {
			throw new InvalidInputException("extraPhotos", "Use at most " + MAX_EXTRA_PHOTOS + " additional photos");
		}
		checkStepPhotos(recipe, photosOfSteps);
		// The photos are stored last, after everything else is known to be valid. If anything goes
		// wrong from here on, the files stored so far are removed again.
		List<String> stored = new ArrayList<>();
		try {
			recipe.setMainPhoto(store(photo, "photo", stored));
			extras.forEach(file -> recipe.getPhotos().add(store(file, "extraPhotos", stored)));
			photosOfSteps.forEach((index, files) -> files.stream().filter(file -> !file.isEmpty()).forEach(
					file -> recipe.getSteps().stream().filter(step -> step.getPosition() == index + 1).findFirst()
							.orElseThrow().getPhotos().add(store(file, "stepPhotos[" + index + "]", stored))));
			return RecipeResponse.from(recipes.save(recipe));
		}
		catch (RuntimeException exception) {
			stored.forEach(imageStorage::delete);
			throw exception;
		}
	}

	private String store(MultipartFile file, String field, List<String> stored) {
		try {
			String url = imageStorage.urlOf(imageStorage.store(file));
			stored.add(url);
			return url;
		}
		catch (InvalidImageException exception) {
			throw new InvalidInputException(field, exception.getMessage());
		}
	}

	/** Photos can only belong to steps of this recipe, and each step has a limit. */
	private void checkStepPhotos(Recipe recipe, Map<Integer, List<MultipartFile>> stepPhotos) {
		stepPhotos.forEach((index, files) -> {
			String field = "stepPhotos[" + index + "]";
			if (index >= recipe.getSteps().size()) {
				throw new InvalidInputException(field, "There is no such step");
			}
			if (files.stream().filter(file -> !file.isEmpty()).count() > MAX_STEP_PHOTOS) {
				throw new InvalidInputException(field, "Use at most " + MAX_STEP_PHOTOS + " photos per step");
			}
		});
	}

	/** The recipes on a profile, the newest first. Empty when there is no active user with that name. */
	@Transactional(readOnly = true)
	public Optional<List<RecipeSummary>> findByAuthor(String username) {
		return users.findByUsernameIgnoreCase(username).filter(User::isEnabled)
				.map(author -> recipes.findByAuthorAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(author).stream()
						.map(RecipeSummary::from).toList());
	}

	@Transactional(readOnly = true)
	public Optional<RecipeResponse> find(Long id) {
		return recipes.findWithDetailsByIdAndDeletedAtIsNull(id).map(RecipeResponse::from);
	}

	public enum DeleteOutcome { DELETED, NOT_FOUND, NOT_THE_AUTHOR }

	/**
	 * Deletes a recipe for its author. The recipe is only marked as deleted, so everything that was
	 * saved with it stays, but it disappears from the profile and cannot be opened any more.
	 */
	@Transactional
	public DeleteOutcome delete(Long userId, Long recipeId) {
		Optional<Recipe> found = recipes.findById(recipeId).filter(recipe -> recipe.getDeletedAt() == null);
		if (found.isEmpty()) {
			return DeleteOutcome.NOT_FOUND;
		}
		Recipe recipe = found.get();
		if (!recipe.getAuthor().getId().equals(userId)) {
			return DeleteOutcome.NOT_THE_AUTHOR;
		}
		recipe.setDeletedAt(java.time.Instant.now());
		return DeleteOutcome.DELETED;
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

	private void addSteps(Recipe recipe, List<RecipeStepRequest> steps) {
		for (int i = 0; i < (steps == null ? 0 : steps.size()); i++) {
			RecipeStepRequest request = steps.get(i);
			if (request.durationSeconds() == null && request.preparationType().durationRequired()) {
				throw new InvalidInputException("steps[" + i + "].durationSeconds", "Enter a duration");
			}
			RecipeStep step = new RecipeStep();
			step.setRecipe(recipe);
			step.setPosition(i + 1);
			step.setTitle(request.title() == null || request.title().isBlank() ? null : request.title().strip());
			step.setText(request.text().strip());
			step.setPreparationType(request.preparationType());
			step.setDurationSeconds(request.durationSeconds());
			recipe.getSteps().add(step);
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
