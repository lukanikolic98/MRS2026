package com.whatscooking.config;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Signs the request in from the access token cookie. A missing, expired or forged token
 * leaves it anonymous. The authenticated principal is the user's id.
 *
 * <p>Spring's resource server support is not used on purpose: it switches CSRF protection
 * off for requests carrying a token, which is unsafe when the token is a cookie.
 */
@RequiredArgsConstructor
class AccessTokenFilter extends OncePerRequestFilter {

	private final JwtDecoder jwtDecoder;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Cookie cookie = WebUtils.getCookie(request, AccessTokenCookie.NAME);
		if (cookie != null) {
			try {
				Jwt jwt = jwtDecoder.decode(cookie.getValue());
				SecurityContext context = SecurityContextHolder.createEmptyContext();
				context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
						Long.valueOf(jwt.getSubject()), null,
						List.of(new SimpleGrantedAuthority(jwt.getClaimAsString("role")))));
				SecurityContextHolder.setContext(context);
			}
			catch (JwtException | IllegalArgumentException exception) {
				logger.debug("Ignoring an unusable access token", exception);
			}
		}
		chain.doFilter(request, response);
	}
}
