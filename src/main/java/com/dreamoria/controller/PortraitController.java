package com.dreamoria.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;\nimport java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/api/portraits")
@CrossOrigin(origins = "*")
public class PortraitController {
    private static final String MODEL = "@cf/black-forest-labs/flux-1-schnell";
    private final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(25)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path portraitDir = Paths.get(System.getProperty("user.home"), ".dreamoria", "portraits");

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@RequestBody Map<String, String> body) {
        try {
            String prompt = body.getOrDefault("prompt", "").trim();
            if (prompt.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Portrait prompt is required."));
            if (prompt.length() > 2048) prompt = prompt.substring(0, 2048);

            String accountId = System.getenv("CLOUDFLARE_ACCOUNT_ID");
            String apiToken = System.getenv("CLOUDFLARE_API_TOKEN");
            if (accountId == null || accountId.isBlank() || apiToken == null || apiToken.isBlank()) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "error", "Cloudflare is not configured. Set CLOUDFLARE_ACCOUNT_ID and CLOUDFLARE_API_TOKEN on the Dreamoria server, then restart it."
                ));
            }

            String endpoint = "https://api.cloudflare.com/client/v4/accounts/" + accountId
                + "/ai/run/" + MODEL;
            Map<String, Object> payload = Map.of("prompt", prompt, "steps", 4);
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + apiToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode root = mapper.readTree(response.body());
            if (response.statusCode() < 200 || response.statusCode() >= 300 || !root.path("success").asBoolean(false)) {
                String detail = root.path("errors").isArray() && root.path("errors").size() > 0
                    ? root.path("errors").get(0).path("message").asText("Cloudflare request failed.")
                    : "Cloudflare image generation failed (HTTP " + response.statusCode() + ").";
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", detail));
            }

            String encoded = root.path("result").path("image").asText("");
            if (encoded.isBlank()) return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", "Cloudflare returned no image data. Please retry."));
            byte[] imageBytes = Base64.getDecoder().decode(encoded);
            if (imageBytes.length < 1000) return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", "Generated image data was incomplete. Please retry."));

            Files.createDirectories(portraitDir);
            String filename = UUID.randomUUID() + ".jpg";
            Files.write(portraitDir.resolve(filename), imageBytes, StandardOpenOption.CREATE_NEW);
            return ResponseEntity.ok(Map.of("done", true, "image", "/api/portraits/files/" + filename));
        } catch (java.net.http.HttpTimeoutException ex) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(Map.of("error", "Image generation timed out. Please try again."));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Portrait generation failed: " + ex.getMessage()));
        }
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        try {
            if (file == null || file.isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Choose an image to upload."));
            if (file.getSize() > 5L * 1024 * 1024) return ResponseEntity.badRequest().body(Map.of("error", "Image must be 5 MB or smaller."));
            String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
            String extension = switch (type) {
                case "image/jpeg", "image/jpg" -> ".jpg";
                case "image/png" -> ".png";
                case "image/webp" -> ".webp";
                case "image/gif" -> ".gif";
                default -> "";
            };
            if (extension.isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Use a JPG, PNG, WebP or GIF image."));
            Files.createDirectories(portraitDir);
            String filename = UUID.randomUUID() + extension;
            Files.copy(file.getInputStream(), portraitDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            return ResponseEntity.ok(Map.of("done", true, "image", "/api/portraits/files/" + filename));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Image upload failed: " + ex.getMessage()));
        }
    }

    @GetMapping("/files/{filename:.+}")
    public ResponseEntity<org.springframework.core.io.Resource> file(@PathVariable String filename) throws Exception {
        if (!filename.matches("[a-f0-9-]{36}\\.(jpg|png|webp|gif)")) return ResponseEntity.badRequest().build();
        Path file = portraitDir.resolve(filename).normalize();
        if (!file.startsWith(portraitDir) || !Files.isRegularFile(file)) return ResponseEntity.notFound().build();
        MediaType contentType = filename.endsWith(".png") ? MediaType.IMAGE_PNG : filename.endsWith(".webp") ? MediaType.parseMediaType("image/webp") : filename.endsWith(".gif") ? MediaType.IMAGE_GIF : MediaType.IMAGE_JPEG;\n        return ResponseEntity.ok().contentType(contentType)
            .cacheControl(CacheControl.noCache()).body(new org.springframework.core.io.FileSystemResource(file));
    }
}
