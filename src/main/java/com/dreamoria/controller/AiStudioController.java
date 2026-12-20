package com.dreamoria.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.*;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = "*")
public class AiStudioController {
    private final RestClient geminiClient;
    private final RestClient openAiClient;
    private final String geminiKey;
    private final String openAiKey;
    private final String geminiModel;
    private final String openAiModel;
    private final ObjectMapper mapper;

    public AiStudioController(
            @Value("${dreamoria.ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/openai}") String geminiBaseUrl,
            @Value("${dreamoria.ai.gemini.api-key:}") String geminiKey,
            @Value("${dreamoria.ai.gemini.model:gemini-2.5-flash}") String geminiModel,
            @Value("${dreamoria.ai.openai.base-url:https://api.openai.com/v1}") String openAiBaseUrl,
            @Value("${dreamoria.ai.openai.api-key:}") String openAiKey,
            @Value("${dreamoria.ai.openai.model:gpt-4o-mini}") String openAiModel,
            ObjectMapper mapper) {
        this.geminiClient = RestClient.builder().baseUrl(geminiBaseUrl).build();
        this.openAiClient = RestClient.builder().baseUrl(openAiBaseUrl).build();
        this.geminiKey = geminiKey == null ? "" : geminiKey.trim();
        this.openAiKey = openAiKey == null ? "" : openAiKey.trim();
        this.geminiModel = geminiModel;
        this.openAiModel = openAiModel;
        this.mapper = mapper;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
            "defaultProvider", "gemini",
            "providers", Map.of(
                "gemini", Map.of("configured", !geminiKey.isBlank(), "model", geminiModel),
                "openai", Map.of("configured", !openAiKey.isBlank(), "model", openAiModel)
            )
        );
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@RequestBody Map<String, Object> body) {
        String type = text(body.get("type")).toLowerCase(Locale.ROOT);
        String request = text(body.get("prompt"));
        String provider = "openai".equalsIgnoreCase(text(body.get("provider"))) ? "openai" : "gemini";
        if (!Set.of("character", "world", "location", "dreamer", "chat").contains(type)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Unsupported AI module."));
        }
        if (request.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Describe what you want the AI to create or improve."));
        if (request.length() > 5000) return ResponseEntity.badRequest().body(Map.of("error", "Prompt is too long (maximum 5,000 characters)."));

        String key = "gemini".equals(provider) ? geminiKey : openAiKey;
        String model = "gemini".equals(provider) ? geminiModel : openAiModel;
        RestClient client = "gemini".equals(provider) ? geminiClient : openAiClient;
        if (key.isBlank()) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "The " + provider + " API key is not configured."));

        Map<String, Object> context = body.get("context") instanceof Map<?, ?> map
            ? stringKeyMap(map) : Map.of();
        String systemPrompt = systemPrompt(type);
        String userPrompt = "User request:\n" + request + "\n\nExisting form data (use as context, improve it; do not discard useful facts):\n"
            + safeJson(context) + ("chat".equals(type)
                ? "\n\nReply naturally in the user's language. Do not return JSON unless the user explicitly asks for it."
                : "\n\nReturn ONLY one valid JSON object. Do not use markdown fences or add commentary. "
                    + "Use only the allowed keys: " + allowedKeys(type) + ". Use strings for long text fields.");
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("temperature", 0.8);
            payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
            ));
            JsonNode response = client.post().uri("/chat/completions")
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .body(payload).retrieve().body(JsonNode.class);
            String answer = response == null ? "" : response.path("choices").path(0).path("message").path("content").asText("").trim();
            if (answer.isBlank()) throw new IllegalStateException("AI provider returned an empty response.");
            if ("chat".equals(type)) return ResponseEntity.ok(Map.of("reply", answer));
            String json = answer.replaceAll("(?s)^\\s*```(?:json)?\\s*", "").replaceAll("(?s)\\s*```\\s*$", "").trim();
            int first = json.indexOf('{');
            int last = json.lastIndexOf('}');
            if (first < 0 || last <= first) throw new IllegalStateException("AI did not return valid JSON. Please try again.");
            @SuppressWarnings("unchecked")
            Map<String, Object> generated = mapper.readValue(json.substring(first, last + 1), Map.class);
            return ResponseEntity.ok(Map.of("provider", provider, "model", model, "data", generated));
        } catch (RestClientException ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", "AI provider request failed. Check the provider key and try again."));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", ex.getMessage() == null ? "Could not parse the AI response." : ex.getMessage()));
        }
    }

    private String systemPrompt(String type) {
        String common = "You are Dreamoria's creative co-writer. Create coherent, original, detailed content. "
            + "Respect the user's constraints, keep continuity with supplied context, avoid contradictory facts, "
            + "and never invent existing database IDs.";
        return switch (type) {
            case "character" -> common + " Build a vivid character profile with believable motivations, strengths, flaws, relationships, abilities and backstory. "
                + "Allowed JSON keys: " + allowedKeys(type) + ".";
            case "world" -> common + " Build an internally consistent fictional world with atmosphere, themes, history hooks and a concise evocative description. "
                + "Allowed JSON keys: " + allowedKeys(type) + ".";
            case "location" -> common + " Create a memorable location that fits its parent world, with sensory detail, mood and story hooks. "
                + "Allowed JSON keys: " + allowedKeys(type) + ".";
            case "dreamer" -> common + " Create a player/dreamer profile, a display name and a simple lowercase username slug containing letters, digits or underscores. "
                + "Allowed JSON keys: " + allowedKeys(type) + ".";
            default -> common + " Answer naturally, in the user's language, with useful next steps.";
        };
    }

    private String allowedKeys(String type) {
        return switch (type) {
            case "character" -> "name, role, icon, bio, personality, stats, traits, flaws, ideals, bonds, quirks, abilities, backstory, archetype, setting, race, age, pronouns, gender, sexuality, orientation, category";
            case "world" -> "name, description, theme, icon";
            case "location" -> "name, description, icon, mood";
            case "dreamer" -> "name, username";
            default -> "reply";
        };
    }

    private Map<String, Object> stringKeyMap(Map<?, ?> input) {
        Map<String, Object> result = new LinkedHashMap<>();
        input.forEach((k, v) -> { if (k != null) result.put(String.valueOf(k), v); });
        return result;
    }
    private String safeJson(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (Exception ex) { return "{}"; }
    }
    private String text(Object value) { return value == null ? "" : String.valueOf(value).trim(); }
}
