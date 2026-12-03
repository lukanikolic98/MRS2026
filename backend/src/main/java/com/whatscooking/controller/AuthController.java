package com.whatscooking.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.config.AccessTokenCookie;
import com.whatscooking.dto.ActivationRequest;
import com.whatscooking.dto.LoginRequest;
import com.whatscooking.dto.RegisterRequest;
import com.whatscooking.dto.UserResponse;
import com.whatscooking.service.ActivationService;
import com.whatscooking.service.LoginService;
import com.whatscooking.service.RegistrationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final RegistrationService registrationService;
	private final ActivationService activationService;
	private final LoginService loginService;
	private final AccessTokenCookie accessTokenCookie;

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public UserResponse register(@Valid @RequestBody RegisterRequest request) {
		return registrationService.register(request);
	}

	/** A POST, so that mail scanners which open links cannot use up the token. */
	@PostMapping("/activate")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void activate(@Valid @RequestBody ActivationRequest request) {
		activationService.activate(request.token());
	}

	/** The token goes only into an HTTP-only cookie, where scripts cannot read it. */
	@PostMapping("/login")
	public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
		LoginService.Session session = loginService.login(request);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, accessTokenCookie.of(session.accessToken()).toString())
				.body(session.user());
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout() {
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, accessTokenCookie.cleared().toString())
				.build();
	}

	@GetMapping("/me")
	public ResponseEntity<UserResponse> currentUser(@AuthenticationPrincipal Long userId) {
		return loginService.findActiveUser(userId)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
	}
}
