package com.whatscooking.controller;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.whatscooking.service.ProfileImageStorage;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageController {

	private final ProfileImageStorage storage;

	@GetMapping("/{name:.+}")
	public ResponseEntity<Resource> image(@PathVariable String name) {
		return storage.find(name)
				.map(path -> ResponseEntity.ok()
						// A changed image gets a new name, so a stored copy never goes stale.
						.cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
						.contentType(typeOf(path))
						.body((Resource) new FileSystemResource(path)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	private static MediaType typeOf(Path path) {
		String name = path.getFileName().toString();
		if (name.endsWith(".png")) {
			return MediaType.IMAGE_PNG;
		}
		if (name.endsWith(".jpg")) {
			return MediaType.IMAGE_JPEG;
		}
		if (name.endsWith(".gif")) {
			return MediaType.IMAGE_GIF;
		}
		return MediaType.valueOf("image/webp");
	}
}
