package com.whatscooking.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Recipe;
import com.whatscooking.model.User;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

	long countByAuthor(User author);

	@EntityGraph(attributePaths = { "author", "mealType", "dishType", "dietTypes", "ingredients",
			"ingredients.ingredient", "ingredients.ingredient.allergens", "ingredients.unit", "photos", "steps", "steps.photos" })
	Optional<Recipe> findWithDetailsById(Long id);
}
