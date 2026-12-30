package com.whatscooking.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Ingredient;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {

	boolean existsByNameIgnoreCase(String name);

	java.util.Optional<com.whatscooking.model.Ingredient> findByNameIgnoreCase(String name);

	@EntityGraph(attributePaths = { "category", "unit", "allergens" })
	List<Ingredient> findAllByOrderByNameAsc();
}
