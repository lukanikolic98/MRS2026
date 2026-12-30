package com.whatscooking.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "ingredient_categories")
@NoArgsConstructor
public class IngredientCategory extends CatalogItem {

	public IngredientCategory(String name) {
		super(name);
	}
}
