package com.whatscooking.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.dto.CatalogResponse;
import com.whatscooking.service.CatalogService;

import lombok.RequiredArgsConstructor;

/** The values recipe authors pick from. Needs a login like the rest of the app. */
@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

	private final CatalogService catalog;

	@GetMapping
	public CatalogResponse catalog() {
		return catalog.catalog();
	}
}
