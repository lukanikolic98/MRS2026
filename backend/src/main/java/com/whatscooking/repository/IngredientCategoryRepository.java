package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.IngredientCategory;

public interface IngredientCategoryRepository extends JpaRepository<IngredientCategory, Long> {

	Optional<IngredientCategory> findByNameIgnoreCase(String name);

	List<IngredientCategory> findAllByOrderByNameAsc();
}
