package com.whatscooking.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whatscooking.model.ActivationToken;

public interface ActivationTokenRepository extends JpaRepository<ActivationToken, Long> {

	Optional<ActivationToken> findByTokenHash(String tokenHash);
}
