package com.whatscooking.model;

import java.time.Instant;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "recipes")
@Getter
@Setter
@NoArgsConstructor
public class Recipe {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "author_id", nullable = false)
	private User author;

	@Column(nullable = false, length = 150)
	private String title;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "meal_type_id", nullable = false)
	private MealType mealType;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "dish_type_id", nullable = false)
	private DishType dishType;

	@ManyToMany(fetch = FetchType.LAZY)
	@JoinTable(name = "recipe_diet_types", joinColumns = @JoinColumn(name = "recipe_id"),
			inverseJoinColumns = @JoinColumn(name = "diet_type_id"))
	private Set<DietType> dietTypes = new LinkedHashSet<>();

	@Column(nullable = false)
	private int servings;

	/** The whole preparation, in seconds. */
	@Column(nullable = false)
	private long totalTimeSeconds;

	/** Where the main photo is served from. */
	@Column(nullable = false, length = 255)
	private String mainPhoto;

	/**
	 * The author's region when the recipe was published. Later changes to the profile do not
	 * change it. Empty when the author had none.
	 */
	@Column(length = 100)
	private String region;

	@OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private Set<RecipeIngredient> ingredients = new LinkedHashSet<>();

	@OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("position")
	private Set<RecipeStep> steps = new LinkedHashSet<>();

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	/**
	 * The allergens of the recipe, worked out from its ingredients every time they are asked for, so
	 * they always match the current ingredients. An ingredient with several allergens adds all of them.
	 */
	public Set<Allergen> allergens() {
		return ingredients.stream().flatMap(line -> line.getIngredient().getAllergens().stream())
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}
}
