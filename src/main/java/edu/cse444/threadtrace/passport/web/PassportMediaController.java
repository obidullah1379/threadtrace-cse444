package edu.cse444.threadtrace.passport.web;

import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Handles product sample image uploads for Digital Product Passports (FR7 / QA5).
 * Stored inside the configured persistent storage directory and served publicly for QR consumers.
 */
@RestController
@Tag(name = "FR7 — Passport Media", description = "Upload and serve product sample photos for Digital Product Passports")
public class PassportMediaController {

    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Pattern SAFE_NAME = Pattern.compile("^[a-zA-Z0-9._-]+$");

    private final Path mediaRoot;

    public PassportMediaController(ThreadTraceProperties properties) {
        this.mediaRoot = Path.of(properties.storage().localDirectory(), "product-media")
                .toAbsolutePath().normalize();
    }

    @PostMapping(value = "/api/v1/passports/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Upload a garment sample photo (.jpg, .png, .webp) for a Digital Product Passport")
    public ResponseEntity<Map<String, String>> uploadProductImage(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file is required");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be 5 MB or smaller");
        }
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!ALLOWED_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPG, PNG, and WEBP images are supported");
        }
        String ext = switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        String filename = "prod-" + UUID.randomUUID() + ext;
        try {
            Files.createDirectories(mediaRoot);
            Path target = mediaRoot.resolve(filename).normalize();
            if (!target.startsWith(mediaRoot)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path");
            }
            Files.write(target, file.getBytes());
            String imageUrl = "/passports/media/" + filename;
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("filename", filename, "imageUrl", imageUrl));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store product image", ex);
        }
    }

    @GetMapping("/passports/media/{filename}")
    @Operation(summary = "Serve an uploaded product sample image publicly for consumer Digital Product Passports")
    public ResponseEntity<byte[]> serveProductImage(@PathVariable String filename) {
        if (filename == null || !SAFE_NAME.matcher(filename).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filename");
        }
        Path target = mediaRoot.resolve(filename).normalize();
        if (!target.startsWith(mediaRoot) || !Files.exists(target)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product image not found");
        }
        try {
            byte[] bytes = Files.readAllBytes(target);
            MediaType mediaType = filename.endsWith(".png") ? MediaType.IMAGE_PNG
                    : filename.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                    : MediaType.IMAGE_JPEG;
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                    .body(bytes);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read product image", ex);
        }
    }
}
