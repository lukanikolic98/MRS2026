package com.whatscooking.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "dish_types")
@NoArgsConstructor
public class DishType extends CatalogItem {

	public DishType(String name) {
		super(name);
	}
}
