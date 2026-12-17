package com.whatscooking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.whatscooking.model.User;

public interface UserRepository extends JpaRepository<User, Long> {

	boolean existsByUsernameIgnoreCase(String username);

	boolean existsByEmailIgnoreCase(String email);

	Optional<User> findByUsernameIgnoreCase(String username);

	Optional<User> findByEmailIgnoreCase(String email);

	/** Active users whose username or email contains the text, ignoring case. */
	@Query("""
			select u from User u
			where u.enabled = true
			and (lower(u.username) like lower(concat('%', :text, '%'))
			or lower(u.email) like lower(concat('%', :text, '%')))
			order by lower(u.username)
			""")
	List<User> search(@Param("text") String text, Pageable limit);
}
