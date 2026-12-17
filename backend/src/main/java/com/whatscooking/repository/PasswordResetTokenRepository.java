package com.whatscooking.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.whatscooking.model.PasswordResetToken;
import com.whatscooking.model.User;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

	Optional<PasswordResetToken> findByTokenHash(String tokenHash);

	/** Returns 0 if the token is already gone, so that only one request can ever use it. */
	@Modifying
	@Query("delete from PasswordResetToken token where token.tokenHash = :tokenHash")
	int deleteByTokenHash(String tokenHash);

	@Modifying
	@Query("delete from PasswordResetToken token where token.user = :user")
	void deleteByUser(User user);
}
