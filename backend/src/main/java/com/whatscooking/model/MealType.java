package com.whatscooking.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "meal_types")
@NoArgsConstructor
public class MealType extends CatalogItem {

	public MealType(String name) {
		super(name);
	}
}
