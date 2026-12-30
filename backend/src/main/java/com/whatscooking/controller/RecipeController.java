package com.whatscooking.controller;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.whatscooking.dto.CreateRecipeRequest;
import com.whatscooking.dto.RecipeResponse;
import com.whatscooking.service.RecipeService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/recipes")
@RequiredArgsConstructor
public class RecipeController {

	private static final Pattern STEP_PHOTOS = Pattern.compile("stepPhotos\\[(\\d{1,4})]");

	private final RecipeService recipeService;

	/**
	 * Publishes a recipe from its data (the "recipe" part, JSON), its cover photo (the "photo" part)
	 * and the photos of its steps. The photos of the first step are the parts named
	 * "stepPhotos[0]", of the second "stepPhotos[1]", and so on. The additional photos of the recipe
	 * are the parts named "extraPhotos". A name can be used many times.
	 */
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<RecipeResponse> create(@AuthenticationPrincipal Long userId,
			@Valid @RequestPart("recipe") CreateRecipeRequest recipe,
			@RequestPart(value = "photo", required = false) MultipartFile photo,
			MultipartHttpServletRequest request) {
		RecipeResponse created = recipeService.create(userId, recipe, photo, request.getFiles("extraPhotos"),
				stepPhotosOf(request));
		return ResponseEntity.created(URI.create("/api/recipes/" + created.id())).body(created);
	}

	/**
	 * Changes a recipe. Only its author can. It takes the same parts as publishing, but the cover
	 * photo is optional: without it the recipe keeps its cover. The photos that stay are named in
	 * the "recipe" part, the new ones are sent as files.
	 */
	@PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public RecipeResponse update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
			@Valid @RequestPart("recipe") CreateRecipeRequest recipe,
			@RequestPart(value = "photo", required = false) MultipartFile photo,
			MultipartHttpServletRequest request) {
		return recipeService.update(userId, id, recipe, photo, request.getFiles("extraPhotos"),
				stepPhotosOf(request));
	}

	private static Map<Integer, List<MultipartFile>> stepPhotosOf(MultipartHttpServletRequest request) {
		Map<Integer, List<MultipartFile>> stepPhotos = new TreeMap<>();
		request.getMultiFileMap().forEach((name, files) -> {
			Matcher matcher = STEP_PHOTOS.matcher(name);
			if (matcher.matches()) {
				stepPhotos.put(Integer.parseInt(matcher.group(1)), files);
			}
		});
		return stepPhotos;
	}

	/** Deletes a recipe. Only its author can. */
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return switch (recipeService.delete(userId, id)) {
			case DELETED -> ResponseEntity.noContent().build();
			case NOT_FOUND -> ResponseEntity.notFound().build();
			case NOT_THE_AUTHOR -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		};
	}

	@GetMapping("/{id}")
	public ResponseEntity<RecipeResponse> recipe(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return recipeService.find(userId, id).map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	/** Marks the recipe as one of my favorites. Doing it again changes nothing. */
	@PutMapping("/{id}/favorite")
	public ResponseEntity<Void> markFavorite(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return recipeService.markFavorite(userId, id) ? ResponseEntity.noContent().build()
				: ResponseEntity.notFound().build();
	}

	/** Removes the recipe from my favorites. */
	@DeleteMapping("/{id}/favorite")
	public ResponseEntity<Void> unmarkFavorite(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		recipeService.unmarkFavorite(userId, id);
		return ResponseEntity.noContent().build();
	}
}
