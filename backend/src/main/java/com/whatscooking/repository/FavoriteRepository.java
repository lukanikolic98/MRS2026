package com.whatscooking.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Favorite;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

	boolean existsByUser_IdAndRecipe_Id(Long userId, Long recipeId);

	void deleteByUser_IdAndRecipe_Id(Long userId, Long recipeId);
}
