package com.whatscooking.exception;

/** An upload that is not a usable image. The message is shown to the user. */
public class InvalidImageException extends RuntimeException {

	public InvalidImageException(String message) {
		super(message);
	}
}
