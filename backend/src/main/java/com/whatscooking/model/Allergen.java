package com.whatscooking.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "allergens")
@NoArgsConstructor
public class Allergen extends CatalogItem {

	public Allergen(String name) {
		super(name);
	}
}
