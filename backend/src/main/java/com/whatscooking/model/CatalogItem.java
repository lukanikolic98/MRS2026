package com.whatscooking.model;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A named entry of one of the lists recipes are described with. */
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
public abstract class CatalogItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 100)
	private String name;

	protected CatalogItem(String name) {
		this.name = name;
	}
}
