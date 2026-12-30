package com.whatscooking.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "diet_types")
@NoArgsConstructor
public class DietType extends CatalogItem {

	public DietType(String name) {
		super(name);
	}
}
