package com.whatscooking.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.dto.AdminUserResponse;
import com.whatscooking.model.Role;
import com.whatscooking.model.User;
import com.whatscooking.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminUserService {

	private static final int MAX_RESULTS = 20;

	private final UserRepository users;

	public List<AdminUserResponse> find(String text) {
		String trimmed = text == null ? "" : text.strip();
		return users.search(trimmed, PageRequest.of(0, MAX_RESULTS)).stream().map(AdminUserResponse::from).toList();
	}

	/**
	 * Makes an active user an administrator. Granting it twice changes nothing. The new role is in
	 * the next access token the user gets, so at the latest 15 minutes from now or at the next login.
	 */
	@Transactional
	public Optional<AdminUserResponse> grantAdmin(Long userId) {
		return users.findById(userId).filter(User::isEnabled).map(user -> {
			user.setRole(Role.ROLE_ADMIN);
			return AdminUserResponse.from(user);
		});
	}
}
