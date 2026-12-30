package com.whatscooking.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import com.whatscooking.dto.UpdateProfileRequest;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.dto.PageResponse;
import com.whatscooking.dto.ProfileResponse;
import com.whatscooking.dto.RecipeSummary;
import com.whatscooking.service.ProfileService;
import com.whatscooking.service.RecipeService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

	private final ProfileService profileService;
	private final RecipeService recipeService;

	/** Replaces the profile image. Answers with the updated profile. */
	@PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ProfileResponse> changeImage(@AuthenticationPrincipal Long userId,
			@RequestPart("image") MultipartFile image) {
		return profileService.changeImage(userId, image)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
	}

	/** Replaces the region and biography. Answers with the updated profile. */
	@PutMapping("/me")
	public ResponseEntity<ProfileResponse> updateProfile(@AuthenticationPrincipal Long userId,
			@Valid @RequestBody UpdateProfileRequest request) {
		return profileService.update(userId, request)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
	}

	/** The public profile of any active user. Needs a login, like the rest of the app. */
	@GetMapping("/{username}")
	public ResponseEntity<ProfileResponse> profileOf(@PathVariable String username) {
		return profileService.findProfileByUsername(username)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	/** A page of the published recipes on a profile (page 1 is the first), the newest first. Needs a login, like the rest of the app. */
	@GetMapping("/{username}/recipes")
	public ResponseEntity<PageResponse<RecipeSummary>> recipesOf(@PathVariable String username,
			@RequestParam(defaultValue = "1") int page) {
		return recipeService.findByAuthor(username, page)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@GetMapping("/me")
	public ResponseEntity<ProfileResponse> myProfile(@AuthenticationPrincipal Long userId) {
		return profileService.findProfile(userId)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
	}
}
