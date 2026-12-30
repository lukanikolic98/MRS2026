package com.whatscooking.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One step of the preparation. The position gives the order, starting at 1. */
@Entity
@Table(name = "recipe_steps")
@Getter
@Setter
@NoArgsConstructor
public class RecipeStep {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "recipe_id", nullable = false)
	private Recipe recipe;

	@Column(nullable = false)
	private int position;

	/** Optional. */
	@Column(length = 150)
	private String title;

	@Column(nullable = false, length = 2000)
	private String text;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PreparationType preparationType;

	/** In seconds. Empty only when the type does not need one. */
	private Long durationSeconds;

	/** The URLs of the photos of this step, in the order they were added. */
	@ElementCollection
	@CollectionTable(name = "recipe_step_photos", joinColumns = @JoinColumn(name = "step_id"))
	@OrderColumn(name = "position")
	@Column(name = "url", nullable = false)
	private List<String> photos = new ArrayList<>();
}
