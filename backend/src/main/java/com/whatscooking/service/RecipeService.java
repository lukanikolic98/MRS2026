package com.whatscooking.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.whatscooking.dto.CreateRecipeRequest;
import com.whatscooking.dto.RecipeResponse;
import com.whatscooking.exception.InvalidCredentialsException;
import com.whatscooking.exception.InvalidImageException;
import com.whatscooking.exception.InvalidInputException;
import com.whatscooking.model.DietType;
import com.whatscooking.model.Recipe;
import com.whatscooking.model.User;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.DishTypeRepository;
import com.whatscooking.repository.MealTypeRepository;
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

	private Set<DietType> dietTypesOf(List<Long> ids) {
		Set<DietType> found = new LinkedHashSet<>();
		for (Long id : new LinkedHashSet<>(ids)) {
			found.add(dietTypes.findById(id)
					.orElseThrow(() -> new InvalidInputException("dietTypeIds", "Choose at least one diet type")));
		}
		return found;
	}
}
