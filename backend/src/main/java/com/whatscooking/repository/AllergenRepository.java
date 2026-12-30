package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.Allergen;

public interface AllergenRepository extends JpaRepository<Allergen, Long> {

	Optional<Allergen> findByNameIgnoreCase(String name);

	List<Allergen> findAllByOrderByNameAsc();
}
