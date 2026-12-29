package com.whatscooking.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.whatscooking.dto.ProfileResponse;
import com.whatscooking.dto.UpdateProfileRequest;
import com.whatscooking.model.User;
import com.whatscooking.repository.RecipeRepository;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProfileService {

	private final UserRepository users;
	private final ProfileImageStorage imageStorage;
	private final RecipeRepository recipes;

	public Optional<ProfileResponse> findProfile(Long userId) {
		return users.findById(userId)
				.filter(User::isEnabled)
				.map(user -> ProfileResponse.from(user, countPublishedRecipes(user)));
	}

	/** Only the region and biography change; the username and everything else stay as they are. */
	@Transactional
	public Optional<ProfileResponse> update(Long userId, UpdateProfileRequest request) {
		return users.findById(userId)
				.filter(User::isEnabled)
				.map(user -> {
					user.setRegion(blankToNull(request.region()));
					user.setBiography(blankToNull(request.biography()));
					return ProfileResponse.from(user, countPublishedRecipes(user));
				});
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	public Optional<ProfileResponse> findProfileByUsername(String username) {
		return users.findByUsernameIgnoreCase(username)
				.filter(User::isEnabled)
				.map(user -> ProfileResponse.from(user, countPublishedRecipes(user)));
	}

	@Transactional
	public Optional<ProfileResponse> changeImage(Long userId, MultipartFile image) {
		Optional<User> found = users.findById(userId).filter(User::isEnabled);
		if (found.isEmpty()) {
			return Optional.empty();
		}
		User user = found.get();
		String previous = user.getProfileImage();
		String stored = imageStorage.store(image);
		user.setProfileImage(imageStorage.urlOf(stored));
		imageStorage.delete(previous);
		return Optional.of(ProfileResponse.from(user, countPublishedRecipes(user)));
	}

	/** Every recipe is published as soon as it is created. */
	private long countPublishedRecipes(User user) {
		return recipes.countByAuthorAndDeletedAtIsNull(user);
	}
}
