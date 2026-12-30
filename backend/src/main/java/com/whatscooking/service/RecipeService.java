package com.whatscooking.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.whatscooking.dto.CreateRecipeRequest;
import com.whatscooking.dto.PageResponse;
import com.whatscooking.dto.RecipeIngredientRequest;
import com.whatscooking.dto.RecipeResponse;
import com.whatscooking.dto.RecipeSummary;
import com.whatscooking.dto.RecipeStepRequest;
import com.whatscooking.exception.InvalidCredentialsException;
import com.whatscooking.exception.InvalidImageException;
import com.whatscooking.exception.InvalidInputException;
import com.whatscooking.model.DietType;
import com.whatscooking.model.Favorite;
import com.whatscooking.model.Ingredient;
import com.whatscooking.model.Recipe;
import com.whatscooking.model.RecipeIngredient;
import com.whatscooking.model.RecipeStep;
import com.whatscooking.model.User;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.FavoriteRepository;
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
	private final FavoriteRepository favorites;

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
		recipe.setRegion(author.getRegion() == null || author.getRegion().isBlank() ? null : author.getRegion().strip());
		fill(recipe, request, Set.of(), Set.of());
		if (photo == null || photo.isEmpty()) {
			throw new InvalidInputException("photo", "Choose a cover photo");
		}
		return saveWithPhotos(recipe, photo, extraPhotos, stepPhotos);
	}

	/**
	 * Changes a recipe for its author, with the same rules as when it was published. The cover photo
	 * stays when no new one is sent. The other photos that stay are named in the request, the rest
	 * are removed. The region, the author and the date of publishing do not change.
	 */
	@Transactional
	public RecipeResponse update(Long userId, Long recipeId, CreateRecipeRequest request, MultipartFile photo,
			List<MultipartFile> extraPhotos, Map<Integer, List<MultipartFile>> stepPhotos) {
		Recipe recipe = recipes.findWithDetailsByIdAndDeletedAtIsNull(recipeId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!recipe.getAuthor().getId().equals(userId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		Set<String> ownExtras = new HashSet<>(recipe.getPhotos());
		Set<String> ownStepPhotos = new HashSet<>();
		recipe.getSteps().forEach(step -> ownStepPhotos.addAll(step.getPhotos()));
		fill(recipe, request, ownExtras, ownStepPhotos);
		return saveWithPhotos(recipe, photo, extraPhotos, stepPhotos)
				.withFavorite(favorites.existsByUser_IdAndRecipe_Id(userId, recipeId));
	}

	/**
	 * Puts the data of the request into the recipe, replacing what it had. The photos that may stay
	 * are only the ones the recipe already has.
	 */
	private void fill(Recipe recipe, CreateRecipeRequest request, Set<String> ownExtras, Set<String> ownStepPhotos) {
		recipe.setTitle(request.title().strip());
		recipe.setMealType(mealTypes.findById(request.mealTypeId())
				.orElseThrow(() -> new InvalidInputException("mealTypeId", "Choose a meal type")));
		recipe.setDishType(dishTypes.findById(request.dishTypeId())
				.orElseThrow(() -> new InvalidInputException("dishTypeId", "Choose a dish type")));
		recipe.setDietTypes(dietTypesOf(request.dietTypeIds()));
		recipe.setServings(request.servings());
		recipe.setTotalTimeSeconds(request.totalTimeSeconds());
		recipe.getIngredients().clear();
		addIngredients(recipe, request.ingredients());
		recipe.getSteps().clear();
		addSteps(recipe, request.steps(), ownStepPhotos);
		// Once the steps have times, the total time is their sum and the sent value is ignored.
		long stepsTotal = recipe.getSteps().stream().map(RecipeStep::getDurationSeconds)
				.filter(java.util.Objects::nonNull).mapToLong(Long::longValue).sum();
		if (stepsTotal > MAX_TOTAL_SECONDS) {
			throw new InvalidInputException("totalTimeSeconds", "The steps add up to more than 30 days");
		}
		if (stepsTotal > 0) {
			recipe.setTotalTimeSeconds(stepsTotal);
		}
		recipe.setStory(request.story() == null || request.story().isBlank() ? null : request.story().strip());
		recipe.getPhotos().clear();
		recipe.getPhotos().addAll(kept(request.keepPhotos(), ownExtras, "extraPhotos"));
	}

	/** The photos to keep, without repeats. Each of them has to be one the recipe has already. */
	private List<String> kept(List<String> urls, Set<String> own, String field) {
		Set<String> kept = new LinkedHashSet<>();
		for (String url : urls == null ? List.<String>of() : urls) {
			if (!own.contains(url)) {
				throw new InvalidInputException(field, "There is no such photo");
			}
			kept.add(url);
		}
		return List.copyOf(kept);
	}

	/**
	 * Adds the new photos to the recipe and saves it. The photos are stored last, after everything
	 * else is known to be valid. If anything goes wrong from here on, the files stored so far are
	 * removed again. Without a cover photo the recipe keeps the one it has.
	 */
	private RecipeResponse saveWithPhotos(Recipe recipe, MultipartFile photo, List<MultipartFile> extraPhotos,
			Map<Integer, List<MultipartFile>> stepPhotos) {
		Map<Integer, List<MultipartFile>> photosOfSteps = stepPhotos == null ? Map.of() : stepPhotos;
		List<MultipartFile> extras = (extraPhotos == null ? List.<MultipartFile>of() : extraPhotos).stream()
				.filter(file -> !file.isEmpty()).toList();
		if (recipe.getPhotos().size() + extras.size() > MAX_EXTRA_PHOTOS) {
			throw new InvalidInputException("extraPhotos", "Use at most " + MAX_EXTRA_PHOTOS + " additional photos");
		}
		checkStepPhotos(recipe, photosOfSteps);
		List<String> stored = new ArrayList<>();
		try {
			if (photo != null && !photo.isEmpty()) {
				recipe.setMainPhoto(store(photo, "photo", stored));
			}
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
			int kept = recipe.getSteps().stream().filter(step -> step.getPosition() == index + 1).findFirst()
					.map(step -> step.getPhotos().size()).orElse(0);
			if (kept + files.stream().filter(file -> !file.isEmpty()).count() > MAX_STEP_PHOTOS) {
				throw new InvalidInputException(field, "Use at most " + MAX_STEP_PHOTOS + " photos per step");
			}
		});
	}

	/** Recipes are listed this many to a page. */
	public static final int PAGE_SIZE = 10;

	/** The newest first. */
	private static Pageable pageRequest(int page) {
		return PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE,
				Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
	}

	/** A page past the end is answered with the last page. */
	private static <E> Page<E> pageOf(int page, Function<Pageable, Page<E>> query) {
		Page<E> result = query.apply(pageRequest(page));
		if (result.getTotalPages() > 0 && result.getNumber() >= result.getTotalPages()) {
			result = query.apply(pageRequest(result.getTotalPages()));
		}
		return result;
	}

	/** A page of the recipes on a profile, the newest first. Empty when there is no active user with that name. */
	@Transactional(readOnly = true)
	public Optional<PageResponse<RecipeSummary>> findByAuthor(String username, int page) {
		return users.findByUsernameIgnoreCase(username).filter(User::isEnabled)
				.map(author -> PageResponse
						.of(pageOf(page, request -> recipes.findByAuthorAndDeletedAtIsNull(author, request))
								.map(RecipeSummary::from)));
	}

	/** A recipe, as the given user sees it: with their favorite mark. */
	@Transactional(readOnly = true)
	public Optional<RecipeResponse> find(Long userId, Long id) {
		return recipes.findWithDetailsByIdAndDeletedAtIsNull(id).map(RecipeResponse::from)
				.map(response -> response.withFavorite(favorites.existsByUser_IdAndRecipe_Id(userId, id)));
	}

	/** A page of the recipes the user marked as favorites, the newest mark first. Deleted recipes are left out. */
	@Transactional(readOnly = true)
	public PageResponse<RecipeSummary> favoritesOf(Long userId, int page) {
		return PageResponse.of(pageOf(page, request -> favorites.findByUser_IdAndRecipe_DeletedAtIsNull(userId, request))
				.map(favorite -> RecipeSummary.from(favorite.getRecipe())));
	}

	/** Marks a recipe as a favorite of the user. Marking it again changes nothing. False when there is no such recipe. */
	@Transactional
	public boolean markFavorite(Long userId, Long recipeId) {
		Optional<Recipe> recipe = recipes.findById(recipeId).filter(found -> found.getDeletedAt() == null);
		if (recipe.isEmpty()) {
			return false;
		}
		if (!favorites.existsByUser_IdAndRecipe_Id(userId, recipeId)) {
			Favorite favorite = new Favorite();
			favorite.setUser(users.getReferenceById(userId));
			favorite.setRecipe(recipe.get());
			favorites.save(favorite);
		}
		return true;
	}

	/** Removes the mark. Nothing happens when the recipe was not a favorite. */
	@Transactional
	public void unmarkFavorite(Long userId, Long recipeId) {
		favorites.deleteByUser_IdAndRecipe_Id(userId, recipeId);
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

	private void addSteps(Recipe recipe, List<RecipeStepRequest> steps, Set<String> ownStepPhotos) {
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
			step.getPhotos().addAll(kept(request.keepPhotos(), ownStepPhotos, "stepPhotos[" + i + "]"));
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
