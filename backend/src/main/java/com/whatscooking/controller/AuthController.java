package com.whatscooking.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.dto.ActivationRequest;
import com.whatscooking.dto.RegisterRequest;
import com.whatscooking.dto.UserResponse;
import com.whatscooking.service.ActivationService;
import com.whatscooking.service.RegistrationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final RegistrationService registrationService;
	private final ActivationService activationService;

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
}
