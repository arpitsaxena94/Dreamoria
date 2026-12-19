package com.dreamoria.controller;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.repo.CharacterRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;
import java.util.Map;

@RestController
@RequestMapping("/api/anime-library")
@CrossOrigin(origins = "*")
public class AnimeLibraryController {
    private final CharacterRepository characters;
    private final RestClient jikan = RestClient.builder().baseUrl("https://api.tenrai.org/v1").defaultHeader("Accept", "application/json").build();
    public AnimeLibraryController(CharacterRepository characters) { this.characters = characters; }

    @GetMapping("/series-search")
    public JsonNode searchSeries(@RequestParam String q, @RequestParam(defaultValue = "1") int page) {
        return jikan.get().uri(uri -> uri.path("/anime").queryParam("q", q.trim()).queryParam("page", Math.max(1, page)).queryParam("limit", 24).build()).retrieve().body(JsonNode.class);
    }

    @GetMapping("/series/{animeId}/characters")
    public JsonNode charactersBySeries(@PathVariable long animeId) {
        return jikan.get().uri("/anime/{id}/characters", animeId).retrieve().body(JsonNode.class);
    }

    @GetMapping("/search")
    public JsonNode search(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "1") int page) {
        if (q.isBlank()) return top(page);
        return jikan.get().uri(uri -> uri.path("/characters").queryParam("q", q.trim()).queryParam("page", Math.max(1,page)).queryParam("limit",24).build()).retrieve().body(JsonNode.class);
    }
    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<?> providerError(RestClientException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", "Anime data provider connection failed: " + ex.getMessage()));
    }

    @GetMapping("/top")
    public JsonNode top(@RequestParam(defaultValue = "1") int page) {
        return jikan.get().uri(uri -> uri.path("/top/characters").queryParam("page", Math.max(1,page)).queryParam("limit",24).build()).retrieve().body(JsonNode.class);
    }
    @PostMapping("/import/{malId}")
    public ResponseEntity<?> importCharacter(@PathVariable long malId) {
        String externalId = String.valueOf(malId);
        if (characters.existsByExternalSourceAndExternalId("MAL", externalId)) return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message","Already imported"));
        try {
            JsonNode response = jikan.get().uri("/characters/{id}/full", malId).retrieve().body(JsonNode.class);
            JsonNode data = response == null ? null : response.path("data");
            if (data == null || data.isMissingNode() || data.isNull()) return ResponseEntity.notFound().build();
            CharacterProfile x = new CharacterProfile();
            x.setName(data.path("name").asText("Unknown Anime Character"));
            x.setRole("Anime Character"); x.setIcon("🎌");
            x.setBio(data.path("about").asText("")); x.setBackstory(data.path("about").asText(""));
            x.setImage(data.path("images").path("jpg").path("image_url").asText(""));
            x.setExternalSource("MAL"); x.setExternalId(externalId);
            x.setSourceUrl(data.path("url").asText("https://myanimelist.net/character/" + malId));
            return ResponseEntity.status(HttpStatus.CREATED).body(characters.save(x));
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 429) return ResponseEntity.status(429).body(Map.of("message","Jikan rate limit reached. Wait a moment and retry."));
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message","Jikan could not provide this character right now."));
        }
    }
}