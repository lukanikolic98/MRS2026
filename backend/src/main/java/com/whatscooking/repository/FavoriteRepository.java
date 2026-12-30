package com.whatscooking.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Favorite;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

	boolean existsByUser_IdAndRecipe_Id(Long userId, Long recipeId);

	void deleteByUser_IdAndRecipe_Id(Long userId, Long recipeId);

	/** One page of the favorites of a user whose recipes are not deleted. The order comes from the page request. */
	@EntityGraph(attributePaths = { "recipe", "recipe.mealType", "recipe.dishType" })
	Page<Favorite> findByUser_IdAndRecipe_DeletedAtIsNull(Long userId, Pageable pageable);
}
