package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.MeasurementUnit;

public interface MeasurementUnitRepository extends JpaRepository<MeasurementUnit, Long> {

	Optional<MeasurementUnit> findByNameIgnoreCase(String name);

	List<MeasurementUnit> findAllByOrderByNameAsc();
}
