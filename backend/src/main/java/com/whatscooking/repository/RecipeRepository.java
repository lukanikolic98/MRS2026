package com.whatscooking.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Recipe;
import com.whatscooking.model.User;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

	/** Deleted recipes are kept in the database but are never counted, listed or opened. */
	long countByAuthorAndDeletedAtIsNull(User author);

	@EntityGraph(attributePaths = { "author", "mealType", "dishType", "dietTypes", "ingredients",
			"ingredients.ingredient", "ingredients.ingredient.allergens", "ingredients.unit", "photos", "steps", "steps.photos" })
	Optional<Recipe> findWithDetailsByIdAndDeletedAtIsNull(Long id);

	/** One page of the recipes of an author. The order comes from the page request. */
	@EntityGraph(attributePaths = { "mealType", "dishType" })
	Page<Recipe> findByAuthorAndDeletedAtIsNull(User author, Pageable pageable);
}
