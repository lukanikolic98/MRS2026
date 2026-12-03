package com.whatscooking.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookies {

	public static final String ACCESS = "access_token";
	public static final String REFRESH = "refresh_token";

	private static final String ACCESS_PATH = "/api";
	/** The refresh token is only ever sent to the endpoints that need it. */
	private static final String REFRESH_PATH = "/api/auth";

	@Value("${app.jwt.valid-for}")
	private Duration accessValidFor;

	@Value("${app.refresh-token.valid-for}")
	private Duration refreshValidFor;

	@Value("${app.cookie.secure}")
	private boolean secure;

	public ResponseCookie access(String token) {
		return cookie(ACCESS, token, ACCESS_PATH, accessValidFor);
	}

	public ResponseCookie refresh(String token) {
		return cookie(REFRESH, token, REFRESH_PATH, refreshValidFor);
	}

	public ResponseCookie clearedAccess() {
		return cookie(ACCESS, "", ACCESS_PATH, Duration.ZERO);
	}

	public ResponseCookie clearedRefresh() {
		return cookie(REFRESH, "", REFRESH_PATH, Duration.ZERO);
	}

	private ResponseCookie cookie(String name, String value, String path, Duration maxAge) {
		return ResponseCookie.from(name, value)
				.httpOnly(true)
				.secure(secure)
				.sameSite("Strict")
				.path(path)
				.maxAge(maxAge)
				.build();
	}
}
