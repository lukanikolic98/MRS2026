package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.DietType;

public interface DietTypeRepository extends JpaRepository<DietType, Long> {

	Optional<DietType> findByNameIgnoreCase(String name);

	List<DietType> findAllByOrderByNameAsc();
}
