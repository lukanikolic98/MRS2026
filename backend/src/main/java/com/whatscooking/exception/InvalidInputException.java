package com.whatscooking.exception;

import lombok.Getter;

/** A value that is refused, with the field the user has to correct. */
@Getter
public class InvalidInputException extends RuntimeException {

	private final String field;

	public InvalidInputException(String field, String message) {
		super(message);
		this.field = field;
	}
}
