package com.whatscooking.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import com.whatscooking.exception.InvalidImageException;

/** Keeps uploaded profile images as files under random names. */
@Component
public class ProfileImageStorage {

	/** The same limit as spring.servlet.multipart.max-file-size, checked here too. */
	private static final long MAX_BYTES = 2L * 1024 * 1024;
	static final String URL_PREFIX = "/api/images/";
	private static final Pattern STORED_NAME = Pattern.compile("[0-9a-f-]{36}\\.(png|jpg|webp|gif)");

	@Value("${app.uploads.dir}")
	private Path directory;

	/**
	 * Saves the image under a new random name and returns the name. The kind of image is decided
	 * from its first bytes, never from the name or type the browser claims.
	 */
	public String store(MultipartFile upload) {
		if (upload.getSize() > MAX_BYTES) {
			throw new MaxUploadSizeExceededException(MAX_BYTES);
		}
		byte[] bytes;
		try {
			bytes = upload.getBytes();
		}
		catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
		String extension = extensionOf(bytes)
				.orElseThrow(() -> new InvalidImageException("Use a PNG, JPEG, WebP or GIF image"));
		String name = UUID.randomUUID() + "." + extension;
		try {
			Files.createDirectories(directory);
			Files.write(directory.resolve(name), bytes);
		}
		catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
		return name;
	}

	public String urlOf(String storedName) {
		return URL_PREFIX + storedName;
	}

	/** Removes the file behind an image URL of ours. Anything else is ignored. */
	public void delete(String url) {
		if (url != null && url.startsWith(URL_PREFIX)) {
			find(url.substring(URL_PREFIX.length())).ifPresent(path -> path.toFile().delete());
		}
	}

	/** The file for a stored name, if it is a name we gave out and the file still exists. */
	public Optional<Path> find(String name) {
		if (!STORED_NAME.matcher(name).matches()) {
			return Optional.empty();
		}
		Path path = directory.resolve(name).normalize();
		return Files.isRegularFile(path) && path.startsWith(directory.normalize())
				? Optional.of(path)
				: Optional.empty();
	}

	private static Optional<String> extensionOf(byte[] bytes) {
		if (startsWith(bytes, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
			return Optional.of("png");
		}
		if (startsWith(bytes, 0xFF, 0xD8, 0xFF)) {
			return Optional.of("jpg");
		}
		if (startsWith(bytes, 'G', 'I', 'F', '8') && bytes.length > 5 && (bytes[4] == '7' || bytes[4] == '9')
				&& bytes[5] == 'a') {
			return Optional.of("gif");
		}
		if (startsWith(bytes, 'R', 'I', 'F', 'F') && bytes.length > 11
				&& Arrays.equals(Arrays.copyOfRange(bytes, 8, 12), new byte[] { 'W', 'E', 'B', 'P' })) {
			return Optional.of("webp");
		}
		return Optional.empty();
	}

	private static boolean startsWith(byte[] bytes, int... prefix) {
		if (bytes.length < prefix.length) {
			return false;
		}
		for (int i = 0; i < prefix.length; i++) {
			if ((bytes[i] & 0xFF) != prefix[i]) {
				return false;
			}
		}
		return true;
	}
}
