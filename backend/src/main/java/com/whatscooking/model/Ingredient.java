package com.whatscooking.model;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ingredients")
@Getter
@Setter
@NoArgsConstructor
public class Ingredient {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 100)
	private String name;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "category_id", nullable = false)
	private IngredientCategory category;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "unit_id", nullable = false)
	private MeasurementUnit unit;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private IngredientType type = IngredientType.GENERIC;

	/** The text color of a branded ingredient, like #1F4E9E. Empty for generic ones. */
	@Column(length = 7)
	private String displayColor;

	/** True for ingredients like salt that can be used "to taste", without a quantity. */
	@Column(nullable = false, columnDefinition = "boolean default false")
	private boolean quantityOptional;

	@ManyToMany(fetch = FetchType.LAZY)
	@JoinTable(name = "ingredient_allergens", joinColumns = @JoinColumn(name = "ingredient_id"),
			inverseJoinColumns = @JoinColumn(name = "allergen_id"))
	private Set<Allergen> allergens = new HashSet<>();
}
