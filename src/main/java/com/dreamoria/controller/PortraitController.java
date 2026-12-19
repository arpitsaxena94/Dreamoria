package com.dreamoria.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/api/portraits")
@CrossOrigin(origins = "*")
public class PortraitController {
    private static final String API = "https://aihorde.net/api/v2";
    private static final String ANONYMOUS_KEY = "0000000000";
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(25)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path portraitDir = Paths.get(System.getProperty("user.home"), ".dreamoria", "portraits");

    private HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
            .header("apikey", ANONYMOUS_KEY)
            .header("Client-Agent", "Dreamoria:1.0.0:local-app")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(60));
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@RequestBody Map<String, String> body) throws Exception {
        String prompt = body.getOrDefault("prompt", "").trim();
        if (prompt.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Portrait prompt is required."));
        if (prompt.length() > 3500) prompt = prompt.substring(0, 3500);

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("width", 512);
        params.put("height", 512);
        params.put("steps", 25);
        params.put("n", 1);
        params.put("cfg_scale", 7);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("prompt", prompt);
        payload.put("params", params);
        payload.put("nsfw", false);
        payload.put("censor_nsfw", true);

        HttpRequest req = request(API + "/generate/async")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
            .build();
        HttpResponse<String> response = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "AI Horde rejected the request: " + response.body()));
        }
        Map<String, Object> result = mapper.readValue(response.body(), new TypeReference<>() {});
        Object id = result.get("id");
        if (id == null) return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "AI Horde did not return a request ID."));
        return ResponseEntity.accepted().body(Map.of("id", id.toString(), "message", "Request queued on AI Horde. Anonymous requests may wait longer."));
    }

    @GetMapping("/status/{id}")
    public ResponseEntity<?> status(@PathVariable String id) throws Exception {
        if (!id.matches("[A-Za-z0-9-]{8,80}")) return ResponseEntity.badRequest().body(Map.of("error", "Invalid generation ID."));
        HttpRequest checkRequest = request(API + "/generate/check/" + id).GET().build();
        HttpResponse<String> checkResponse = client.send(checkRequest, HttpResponse.BodyHandlers.ofString());
        if (checkResponse.statusCode() < 200 || checkResponse.statusCode() >= 300)
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Could not check AI Horde queue."));
        Map<String, Object> check = mapper.readValue(checkResponse.body(), new TypeReference<>() {});
        if (Boolean.TRUE.equals(check.get("faulted")))
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "AI Horde could not complete this image. Please retry."));
        if (!Boolean.TRUE.equals(check.get("done")))
            return ResponseEntity.ok(Map.of("done", false, "wait", check.getOrDefault("wait_time", 0), "queuePosition", check.getOrDefault("queue_position", 0)));

        HttpRequest resultRequest = request(API + "/generate/status/" + id).GET().build();
        HttpResponse<String> resultResponse = client.send(resultRequest, HttpResponse.BodyHandlers.ofString());
        if (resultResponse.statusCode() < 200 || resultResponse.statusCode() >= 300)
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Image finished but result could not be retrieved."));
        Map<String, Object> result = mapper.readValue(resultResponse.body(), new TypeReference<>() {});
        Object raw = result.get("generations");
        if (!(raw instanceof List<?> generations) || generations.isEmpty())
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "AI Horde returned no image. Please retry."));
        Object first = generations.get(0);
        if (!(first instanceof Map<?, ?> generation) || generation.get("img") == null)
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "AI Horde image URL is missing."));
        String imageUrl = generation.get("img").toString();
        if (!imageUrl.startsWith("https://")) return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "AI Horde returned an unsafe image URL."));

        HttpRequest imageRequest = HttpRequest.newBuilder(URI.create(imageUrl)).timeout(Duration.ofSeconds(90)).GET().build();
        HttpResponse<byte[]> imageResponse = client.send(imageRequest, HttpResponse.BodyHandlers.ofByteArray());
        if (imageResponse.statusCode() != 200 || imageResponse.body().length < 1000)
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Could not download generated portrait."));
        Files.createDirectories(portraitDir);
        String filename = UUID.randomUUID() + ".webp";
        // AI Horde commonly returns WebP; preserve the response content type's extension when known.
        String contentType = imageResponse.headers().firstValue("content-type").orElse("image/webp");
        if (contentType.contains("png")) filename = filename.replace(".webp", ".png");
        else if (contentType.contains("jpeg") || contentType.contains("jpg")) filename = filename.replace(".webp", ".jpg");
        Files.write(portraitDir.resolve(filename), imageResponse.body(), StandardOpenOption.CREATE_NEW);
        return ResponseEntity.ok(Map.of("done", true, "image", "/api/portraits/files/" + filename));
    }

    @GetMapping("/files/{filename:.+}")
    public ResponseEntity<org.springframework.core.io.Resource> file(@PathVariable String filename) throws Exception {
        if (!filename.matches("[a-f0-9-]{36}\\.(webp|png|jpg)")) return ResponseEntity.badRequest().build();
        Path file = portraitDir.resolve(filename).normalize();
        if (!file.startsWith(portraitDir) || !Files.isRegularFile(file)) return ResponseEntity.notFound().build();
        String lower = filename.toLowerCase(Locale.ROOT);
        MediaType type = lower.endsWith(".png") ? MediaType.IMAGE_PNG : lower.endsWith(".jpg") ? MediaType.IMAGE_JPEG : MediaType.parseMediaType("image/webp");
        return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.noCache()).body(new org.springframework.core.io.FileSystemResource(file));
    }
}
