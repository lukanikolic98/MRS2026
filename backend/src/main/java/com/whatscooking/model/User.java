package com.whatscooking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 30)
	private String username;

	/** Stored in lower case. */
	@Column(nullable = false, unique = true, length = 254)
	private String email;

	@Column(nullable = false)
	private String passwordHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Role role = Role.ROLE_USER;

	/** Shown on the profile. Empty until the user sets them. */
	@Column(length = 100)
	private String region;

	@Column(length = 1000)
	private String biography;

	/** Where the profile image is stored. Empty means the default image is shown. */
	@Column(length = 255)
	private String profileImage;

	/** False while the account is pending activation. */
	@Column(nullable = false)
	private boolean enabled = false;
}
