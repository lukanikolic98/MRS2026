package com.whatscooking.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.dto.PageResponse;
import com.whatscooking.dto.RecipeSummary;
import com.whatscooking.service.RecipeService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

	private final RecipeService recipeService;

	/**
	 * A page of my favorite recipes (page 1 is the first), the one marked last first. There is no way to ask for the list of someone
	 * else: it is always the list of the user who asks.
	 */
	@GetMapping
	public PageResponse<RecipeSummary> mine(@AuthenticationPrincipal Long userId,
			@RequestParam(defaultValue = "1") int page) {
		return recipeService.favoritesOf(userId, page);
	}
}
