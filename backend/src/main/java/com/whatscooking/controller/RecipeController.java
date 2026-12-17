package com.whatscooking.controller;

import java.net.URI;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.whatscooking.dto.CreateRecipeRequest;
import com.whatscooking.dto.RecipeResponse;
import com.whatscooking.service.RecipeService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/recipes")
@RequiredArgsConstructor
public class RecipeController {

	private final RecipeService recipeService;

	/** Publishes a recipe from its data (the "recipe" part, JSON) and its main photo (the "photo" part). */
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<RecipeResponse> create(@AuthenticationPrincipal Long userId,
			@Valid @RequestPart("recipe") CreateRecipeRequest recipe,
			@RequestPart(value = "photo", required = false) MultipartFile photo) {
		RecipeResponse created = recipeService.create(userId, recipe, photo);
		return ResponseEntity.created(URI.create("/api/recipes/" + created.id())).body(created);
	}

	@GetMapping("/{id}")
	public ResponseEntity<RecipeResponse> recipe(@PathVariable Long id) {
		return recipeService.find(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
	}
}
