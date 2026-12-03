package com.whatscooking.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AccessTokenCookie {

	public static final String NAME = "access_token";

	@Value("${app.jwt.valid-for}")
	private Duration validFor;

	@Value("${app.cookie.secure}")
	private boolean secure;

	public ResponseCookie of(String token) {
		return cookie(token, validFor);
	}

	public ResponseCookie cleared() {
		return cookie("", Duration.ZERO);
	}

	private ResponseCookie cookie(String value, Duration maxAge) {
		return ResponseCookie.from(NAME, value)
				.httpOnly(true)
				.secure(secure)
				.sameSite("Strict")
				.path("/api")
				.maxAge(maxAge)
				.build();
	}
}
