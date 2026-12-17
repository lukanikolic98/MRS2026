package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.MealType;

public interface MealTypeRepository extends JpaRepository<MealType, Long> {

	Optional<MealType> findByNameIgnoreCase(String name);

	List<MealType> findAllByOrderByNameAsc();
}
