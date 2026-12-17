package com.whatscooking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A unit ingredients are measured in, such as gram or tablespoon. */
@Entity
@Table(name = "measurement_units")
@Getter
@NoArgsConstructor
public class MeasurementUnit extends CatalogItem {

	@Column(nullable = false, length = 20)
	private String symbol;

	public MeasurementUnit(String name, String symbol) {
		super(name);
		this.symbol = symbol;
	}
}
