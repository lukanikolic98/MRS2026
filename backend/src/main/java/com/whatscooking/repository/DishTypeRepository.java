package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.DishType;

public interface DishTypeRepository extends JpaRepository<DishType, Long> {

	Optional<DishType> findByNameIgnoreCase(String name);

	List<DishType> findAllByOrderByNameAsc();
}
