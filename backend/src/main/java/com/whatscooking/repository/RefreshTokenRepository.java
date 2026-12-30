package com.whatscooking.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.whatscooking.model.RefreshToken;
import com.whatscooking.model.User;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/** Returns 0 if the token is already gone, so that only one request can ever use it. */
	@Modifying
	@Query("delete from RefreshToken token where token.tokenHash = :tokenHash")
	int deleteByTokenHash(String tokenHash);

	/** Ends every session of a user. */
	@Modifying
	@Query("delete from RefreshToken token where token.user = :user")
	void deleteByUser(User user);
}
