package com.whatscooking.exception;

import java.util.Map;

import lombok.Getter;

@Getter
public class AlreadyTakenException extends RuntimeException {

	private final transient Map<String, String> errors;

	public AlreadyTakenException(Map<String, String> errors) {
		super("Already taken: " + errors.keySet());
		this.errors = errors;
	}
}
