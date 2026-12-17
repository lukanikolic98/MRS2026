package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.whatscooking.model.User;
import com.whatscooking.repository.ActivationTokenRepository;
import com.whatscooking.repository.PasswordResetTokenRepository;
import com.whatscooking.repository.RefreshTokenRepository;
import com.whatscooking.repository.UserRepository;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:profileimage")
@AutoConfigureMockMvc
class ProfileImageTests {

	private static Path uploads;

	@DynamicPropertySource
	static void uploadsFolder(DynamicPropertyRegistry registry) throws IOException {
		uploads = Files.createTempDirectory("whatscooking-uploads");
		registry.add("app.uploads.dir", () -> uploads.toString());
	}

	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4 };
	private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4 };

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private RefreshTokenRepository refreshTokens;

	@Autowired
	private ActivationTokenRepository activationTokens;

	@Autowired
	private PasswordResetTokenRepository resetTokens;

	private Cookie access;

	@BeforeEach
	void createUser() throws Exception {
		resetTokens.deleteAll();
		refreshTokens.deleteAll();
		activationTokens.deleteAll();
		users.deleteAll();
		try (Stream<Path> files = Files.list(uploads)) {
			files.forEach(file -> file.toFile().delete());
		}
		User user = new User();
		user.setUsername("chef");
		user.setEmail("chef@example.com");
		user.setPasswordHash(passwordEncoder.encode("secret123"));
		user.setEnabled(true);
		users.save(user);
		access = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"chef\",\"password\":\"secret123\"}"))
				.andReturn().getResponse().getCookie("access_token");
	}

	@Test
	void savesTheImageAndServesItToAnyone() throws Exception {
		String url = upload("image", "me.png", "image/png", PNG)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profileImage").value(org.hamcrest.Matchers.startsWith("/api/images/")))
				.andReturn().getResponse().getContentAsString().replaceAll(".*\"profileImage\":\"([^\"]+)\".*", "$1");

		mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
				.andExpect(content().bytes(PNG));
		mvc.perform(get("/api/profile/me").cookie(access)).andExpect(jsonPath("$.profileImage").value(url));
	}

	@Test
	void aNewImageReplacesTheOldOneAndRemovesItsFile() throws Exception {
		upload("image", "me.png", "image/png", PNG).andExpect(status().isOk());
		String first = users.findAll().get(0).getProfileImage();

		upload("image", "me.jpg", "image/jpeg", JPEG).andExpect(status().isOk());

		String second = users.findAll().get(0).getProfileImage();
		assertThat(second).isNotEqualTo(first).endsWith(".jpg");
		mvc.perform(get(first)).andExpect(status().isNotFound());
		mvc.perform(get(second)).andExpect(status().isOk());
		try (Stream<Path> files = Files.list(uploads)) {
			assertThat(files.count()).isOne();
		}
	}

	@Test
	void decidesWhatAnImageIsFromItsContentNotItsName() throws Exception {
		upload("image", "me.png", "image/png", "<script>alert(1)</script>".getBytes())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.image").exists());
		upload("image", "me.svg", "image/svg+xml", "<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes())
				.andExpect(status().isBadRequest());
		upload("image", "empty.png", "image/png", new byte[0]).andExpect(status().isBadRequest());
		assertThat(users.findAll().get(0).getProfileImage()).isNull();
	}

	@Test
	void refusesAnImageOverTwoMegabytes() throws Exception {
		byte[] large = new byte[3 * 1024 * 1024];
		System.arraycopy(PNG, 0, large, 0, PNG.length);

		upload("image", "big.png", "image/png", large)
				.andExpect(status().isPayloadTooLarge())
				.andExpect(jsonPath("$.errors.image").exists());
	}

	@Test
	void needsAnImageALoginAndTheCsrfToken() throws Exception {
		mvc.perform(multipart("/api/profile/image").with(csrf()).cookie(access))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.image").exists());
		mvc.perform(multipart("/api/profile/image").file(new MockMultipartFile("image", "me.png", "image/png", PNG))
				.with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(multipart("/api/profile/image").file(new MockMultipartFile("image", "me.png", "image/png", PNG))
				.cookie(access)).andExpect(status().isForbidden());
	}

	@Test
	void servesOnlyTheFilesItGaveOut() throws Exception {
		Files.writeString(uploads.getParent().resolve("secret.txt"), "secret");

		mvc.perform(get("/api/images/..%2Fsecret.txt")).andExpect(status().is4xxClientError());
		mvc.perform(get("/api/images/secret.txt")).andExpect(status().isNotFound());
		mvc.perform(get("/api/images/00000000-0000-0000-0000-000000000000.png")).andExpect(status().isNotFound());
	}

	private ResultActions upload(String part, String filename, String type, byte[] bytes) throws Exception {
		return mvc.perform(multipart("/api/profile/image")
				.file(new MockMultipartFile(part, filename, type, bytes)).with(csrf()).cookie(access));
	}
}
