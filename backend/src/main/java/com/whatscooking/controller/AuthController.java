package com.whatscooking.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.config.AuthCookies;
import com.whatscooking.dto.ActivationRequest;
import com.whatscooking.dto.ChangePasswordRequest;
import com.whatscooking.dto.ForgotPasswordRequest;
import com.whatscooking.dto.LoginRequest;
import com.whatscooking.dto.ResetPasswordRequest;
import com.whatscooking.dto.RegisterRequest;
import com.whatscooking.dto.UserResponse;
import com.whatscooking.service.ActivationService;
import com.whatscooking.service.LoginService;
import com.whatscooking.service.PasswordChangeService;
import com.whatscooking.service.PasswordResetService;
import com.whatscooking.service.RegistrationService;
import com.whatscooking.service.SessionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final RegistrationService registrationService;
	private final ActivationService activationService;
	private final LoginService loginService;
	private final PasswordResetService passwordResetService;
	private final PasswordChangeService passwordChangeService;
	private final SessionService sessionService;
	private final AuthCookies cookies;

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

	/** The tokens go only into HTTP-only cookies, where scripts cannot read them. */
	@PostMapping("/login")
	public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
		return loggedIn(loginService.login(request));
	}

	/** Trades the refresh token for a new pair, so the user stays logged in. */
	@PostMapping("/refresh")
	public ResponseEntity<UserResponse> refresh(
			@CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken) {
		return loggedIn(sessionService.refresh(refreshToken));
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(
			@CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken) {
		sessionService.end(refreshToken);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookies.clearedAccess().toString(), cookies.clearedRefresh().toString())
				.build();
	}

	private ResponseEntity<UserResponse> loggedIn(SessionService.Session session) {
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookies.access(session.accessToken()).toString(),
						cookies.refresh(session.refreshToken()).toString())
				.body(session.user());
	}

	/** Always answers the same way, so that it does not reveal which emails are registered. */
	@PostMapping("/forgot-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
		passwordResetService.requestReset(request.email());
	}

	@PostMapping("/reset-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		passwordResetService.reset(request.token(), request.password());
	}

	/** Ends the other sessions of the user and continues this one with fresh tokens. */
	@PostMapping("/change-password")
	public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Long userId,
			@Valid @RequestBody ChangePasswordRequest request) {
		SessionService.Session session = passwordChangeService.change(userId, request.currentPassword(),
				request.password());
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookies.access(session.accessToken()).toString(),
						cookies.refresh(session.refreshToken()).toString())
				.build();
	}

	@GetMapping("/me")
	public ResponseEntity<UserResponse> currentUser(@AuthenticationPrincipal Long userId) {
		return loginService.findActiveUser(userId)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
	}
}
