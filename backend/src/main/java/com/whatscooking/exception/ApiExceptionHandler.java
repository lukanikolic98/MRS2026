package com.whatscooking.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mail.MailException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.whatscooking.dto.ErrorResponse;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

	/** Checks across fields are reported on the field the user has to correct. */
	private static final Map<String, String> FIELD_ALIASES = Map.of(
			"passwordShortEnough", "password",
			"passwordConfirmed", "confirmPassword");

	@ExceptionHandler(MethodArgumentNotValidException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalid(MethodArgumentNotValidException exception) {
		Map<String, String> errors = new LinkedHashMap<>();
		exception.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(
				FIELD_ALIASES.getOrDefault(error.getField(), error.getField()),
				error.getDefaultMessage()));
		return new ErrorResponse(errors);
	}

	@ExceptionHandler(AlreadyTakenException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErrorResponse taken(AlreadyTakenException exception) {
		return new ErrorResponse(exception.getErrors());
	}

	@ExceptionHandler(InvalidActivationTokenException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidToken() {
		return new ErrorResponse(Map.of("token", "This activation link is invalid, expired or already used"));
	}

	@ExceptionHandler(InvalidResetTokenException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidResetToken() {
		return new ErrorResponse(Map.of("token", "This reset link is invalid, expired or already used"));
	}

	@ExceptionHandler(InvalidPasswordChangeException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidPasswordChange(InvalidPasswordChangeException exception) {
		return new ErrorResponse(Map.of(exception.getField(), exception.getMessage()));
	}

	@ExceptionHandler(InvalidImageException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidImage(InvalidImageException exception) {
		return new ErrorResponse(Map.of("image", exception.getMessage()));
	}

	@ExceptionHandler(MissingServletRequestPartException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse missingPart(MissingServletRequestPartException exception) {
		String part = exception.getRequestPartName();
		return new ErrorResponse(Map.of(part, "photo".equals(part) ? "Choose a cover photo" : "Choose an image"));
	}

	/** A value that cannot be read, such as a preparation type that does not exist. */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse unreadable() {
		return new ErrorResponse(Map.of("form", "The request could not be read"));
	}

	@ExceptionHandler(InvalidInputException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidInput(InvalidInputException exception) {
		return new ErrorResponse(Map.of(exception.getField(), exception.getMessage()));
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	@ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
	ErrorResponse imageTooLarge() {
		return new ErrorResponse(Map.of("image", "The image is too large. Choose one up to 2 MB."));
	}

	@ExceptionHandler(MailException.class)
	@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
	ErrorResponse mailFailed(MailException exception) {
		log.error("Could not send email", exception);
		return new ErrorResponse(Map.of("form", "We couldn't send the email. Please try again later."));
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	ErrorResponse invalidCredentials() {
		return new ErrorResponse(Map.of("form", "Incorrect username, email or password"));
	}

	@ExceptionHandler(AccountNotActivatedException.class)
	@ResponseStatus(HttpStatus.FORBIDDEN)
	ErrorResponse notActivated() {
		return new ErrorResponse(Map.of("form", "Activate your account first, using the link we emailed you"));
	}

	@ExceptionHandler(InvalidRefreshTokenException.class)
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	ErrorResponse sessionEnded() {
		return new ErrorResponse(Map.of("form", "Your session has ended. Log in again."));
	}

	/** Backstop for two registrations racing past the uniqueness checks. */
	@ExceptionHandler(DataIntegrityViolationException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErrorResponse conflict() {
		return new ErrorResponse(Map.of("username", "Username or email is already taken"));
	}
}
