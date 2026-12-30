package com.whatscooking.exception;

import lombok.Getter;

/** A password change that was refused, with the field the user has to correct. */
@Getter
public class InvalidPasswordChangeException extends RuntimeException {

	private final String field;

	public InvalidPasswordChangeException(String field, String message) {
		super(message);
		this.field = field;
	}
}
