package com.whatscooking.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.dto.AdminUserResponse;
import com.whatscooking.service.AdminUserService;

import lombok.RequiredArgsConstructor;

/** Only administrators reach these: SecurityConfig protects everything under /api/admin. */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

	private final AdminUserService adminUsers;

	@GetMapping
	public List<AdminUserResponse> find(@RequestParam(defaultValue = "") String query) {
		return adminUsers.find(query);
	}

	@PostMapping("/{id}/admin")
	public ResponseEntity<AdminUserResponse> grantAdmin(@PathVariable Long id) {
		return adminUsers.grantAdmin(id)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}
}
