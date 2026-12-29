package com.whatscooking.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.dto.RecipeSummary;
import com.whatscooking.service.RecipeService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

	private final RecipeService recipeService;

	/**
	 * My favorite recipes, the one marked last first. There is no way to ask for the list of someone
	 * else: it is always the list of the user who asks.
	 */
	@GetMapping
	public List<RecipeSummary> mine(@AuthenticationPrincipal Long userId) {
		return recipeService.favoritesOf(userId);
	}
}
