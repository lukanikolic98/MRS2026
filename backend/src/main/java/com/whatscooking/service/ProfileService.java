package com.whatscooking.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.whatscooking.dto.ProfileResponse;
import com.whatscooking.model.User;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProfileService {

	private final UserRepository users;

	public Optional<ProfileResponse> findProfile(Long userId) {
		return users.findById(userId)
				.filter(User::isEnabled)
				.map(user -> ProfileResponse.from(user, countPublishedRecipes(user)));
	}

	/** Recipes do not exist yet, so nobody has published any. */
	private long countPublishedRecipes(User user) {
		return 0;
	}
}
