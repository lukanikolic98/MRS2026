package com.whatscooking.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Favorite;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

	boolean existsByUser_IdAndRecipe_Id(Long userId, Long recipeId);

	void deleteByUser_IdAndRecipe_Id(Long userId, Long recipeId);

	/** The favorites of a user whose recipes are not deleted, the newest mark first. */
	@EntityGraph(attributePaths = { "recipe", "recipe.mealType", "recipe.dishType", "recipe.dietTypes" })
	List<Favorite> findByUser_IdAndRecipe_DeletedAtIsNullOrderByCreatedAtDescIdDesc(Long userId);
}
