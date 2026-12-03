package com.whatscooking.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.dto.UserResponse;
import com.whatscooking.exception.InvalidRefreshTokenException;
import com.whatscooking.model.RefreshToken;
import com.whatscooking.model.User;
import com.whatscooking.repository.RefreshTokenRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionService {

	public record Session(UserResponse user, String accessToken, String refreshToken) {
	}

	private final RefreshTokenRepository refreshTokens;
	private final TokenService tokenService;

	@Value("${app.refresh-token.valid-for}")
	private Duration validFor;

	@Transactional
	public Session start(User user) {
		String token = OpaqueTokens.generate();
		RefreshToken stored = new RefreshToken();
		stored.setTokenHash(OpaqueTokens.hash(token));
		stored.setUser(user);
		stored.setExpiresAt(Instant.now().plus(validFor));
		refreshTokens.save(stored);
		return new Session(UserResponse.from(user), tokenService.accessToken(user), token);
	}

	/** Uses up the refresh token and continues the session with a new one. */
	@Transactional
	public Session refresh(String token) {
		if (token == null) {
			throw new InvalidRefreshTokenException();
		}
		String hash = OpaqueTokens.hash(token);
		User user = refreshTokens.findByTokenHash(hash)
				.filter(found -> found.getExpiresAt().isAfter(Instant.now()))
				.map(RefreshToken::getUser)
				.filter(User::isEnabled)
				.orElseThrow(InvalidRefreshTokenException::new);
		Session next = start(user);
		if (refreshTokens.deleteByTokenHash(hash) == 0) {
			throw new InvalidRefreshTokenException();
		}
		return next;
	}

	@Transactional
	public void end(String token) {
		if (token != null) {
			refreshTokens.deleteByTokenHash(OpaqueTokens.hash(token));
		}
	}
}
