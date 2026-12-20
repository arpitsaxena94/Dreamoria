package com.dreamoria.controller;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.model.RoleplayMessage;
import com.dreamoria.model.RoleplaySession;
import com.dreamoria.model.RoleplayTrail;
import com.dreamoria.repo.CharacterRepository;
import com.dreamoria.repo.RoleplayMessageRepository;
import com.dreamoria.repo.RoleplaySessionRepository;
import com.dreamoria.repo.RoleplayTrailRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.HttpStatusCodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

@RestController
@RequestMapping("/api/roleplay")
@CrossOrigin(origins = "*")
public class RoleplayController {
    private static final Logger log = LoggerFactory.getLogger(RoleplayController.class);
    private final CharacterRepository characters;
    private final RoleplaySessionRepository sessions;
    private final RoleplayMessageRepository messages;
    private final RoleplayTrailRepository trails;
    private final RestClient openAiClient;
    private final RestClient geminiClient;
    private final String openAiApiKey;
    private final String geminiApiKey;
    private final String openAiModel;
    private final String geminiModel;

    public RoleplayController(
            CharacterRepository characters,
            RoleplaySessionRepository sessions,
            RoleplayMessageRepository messages,
            RoleplayTrailRepository trails,
            @Value("${dreamoria.ai.openai.base-url:https://api.openai.com/v1}") String openAiBaseUrl,
            @Value("${dreamoria.ai.openai.api-key:}") String openAiApiKey,
            @Value("${dreamoria.ai.openai.model:gpt-4o-mini}") String openAiModel,
            @Value("${dreamoria.ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/openai}") String geminiBaseUrl,
            @Value("${dreamoria.ai.gemini.api-key:}") String geminiApiKey,
            @Value("${dreamoria.ai.gemini.model:gemini-2.5-flash}") String geminiModel) {
        this.characters = characters;
        this.sessions = sessions;
        this.messages = messages;
        this.trails = trails;
        this.openAiApiKey = openAiApiKey == null ? "" : openAiApiKey.trim();
        this.geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        this.openAiModel = openAiModel;
        this.geminiModel = geminiModel;
        this.openAiClient = RestClient.builder().baseUrl(withTrailingSlash(openAiBaseUrl)).build();
        this.geminiClient = RestClient.builder().baseUrl(withTrailingSlash(geminiBaseUrl)).build();
    }

    @GetMapping("/ai-config")
    public Map<String, Object> aiConfig() {
        return Map.of(
            "defaultProvider", "gemini",
            "providers", Map.of(
                "gemini", Map.of("configured", !geminiApiKey.isBlank(), "model", geminiModel),
                "openai", Map.of("configured", !openAiApiKey.isBlank(), "model", openAiModel)
            )
        );
    }

    @GetMapping("/sessions")
    public List<RoleplaySession> listSessions() {
        return sessions.findAllByOrderByUpdatedAtDesc();
    }

    @PostMapping("/sessions")
    public ResponseEntity<?> createSession(@RequestBody Map<String, Object> body) {
        Long characterId = number(body.get("characterId"));
        if (characterId == null) return ResponseEntity.badRequest().body(Map.of("error", "Choose a character."));
        Optional<CharacterProfile> character = characters.findById(characterId);
        if (character.isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Character not found."));

        String title = string(body.get("title"));
        if (title.isBlank()) title = character.get().getName() + " — New Roleplay";
        if (title.length() > 180) title = title.substring(0, 180);
        String scenario = string(body.get("scenario"));
        if (scenario.length() > 5000) scenario = scenario.substring(0, 5000);

        RoleplaySession session = new RoleplaySession();
        session.setCharacterId(characterId);
        session.setTitle(title);
        session.setScenario(scenario);
        return ResponseEntity.status(HttpStatus.CREATED).body(sessions.save(session));
    }

    @GetMapping("/sessions/{id}/messages")
    public ResponseEntity<?> getMessages(@PathVariable Long id) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(messages.findBySessionIdOrderByCreatedAtAsc(id));
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> deleteSession(@PathVariable Long id) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        messages.deleteBySessionId(id);
        trails.deleteBySessionId(id);
        sessions.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessions/{id}/trails")
    public ResponseEntity<?> getTrails(@PathVariable Long id) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(trails.findBySessionIdOrderByCreatedAtDesc(id));
    }

    @PostMapping("/sessions/{id}/trails")
    public ResponseEntity<?> createTrail(@PathVariable Long id, @RequestBody Map<String, String> body) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        String title = string(body.get("title"));
        String content = string(body.get("content"));
        String type = string(body.get("type")).toUpperCase(Locale.ROOT);
        if (title.isBlank()) title = "Story milestone";
        if (content.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Add a note or story moment."));
        if (title.length() > 160) title = title.substring(0, 160);
        if (content.length() > 8000) content = content.substring(0, 8000);
        if (!Set.of("MILESTONE", "PLOT_TWIST", "CHARACTER", "NOTE").contains(type)) type = "MILESTONE";
        return ResponseEntity.status(HttpStatus.CREATED).body(trails.save(new RoleplayTrail(id, title, content, type)));
    }

    @DeleteMapping("/sessions/{id}/trails/{trailId}")
    public ResponseEntity<Void> deleteTrail(@PathVariable Long id, @PathVariable Long trailId) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        Optional<RoleplayTrail> trail = trails.findById(trailId);
        if (trail.isEmpty() || !id.equals(trail.get().getSessionId())) return ResponseEntity.notFound().build();
        trails.deleteById(trailId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sessions/{id}/messages")
    public ResponseEntity<?> sendMessage(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Optional<RoleplaySession> sessionOpt = sessions.findById(id);
        if (sessionOpt.isEmpty()) return ResponseEntity.notFound().build();

        String content = body.getOrDefault("content", "").trim();
        if (content.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty."));
        if (content.length() > 8000) return ResponseEntity.badRequest().body(Map.of("error", "Message is too long (maximum 8,000 characters)."));

        RoleplaySession session = sessionOpt.get();
        CharacterProfile character = characters.findById(session.getCharacterId()).orElse(null);
        if (character == null) return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "The linked character no longer exists."));

        RoleplayMessage userMessage = messages.save(new RoleplayMessage(id, "USER", content));
        session.touch();
        sessions.save(session);
        String provider = "openai".equalsIgnoreCase(body.getOrDefault("provider", "gemini")) ? "openai" : "gemini";
        String selectedKey = "gemini".equals(provider) ? geminiApiKey : openAiApiKey;
        String selectedModel = "gemini".equals(provider) ? geminiModel : openAiModel;
        RestClient selectedClient = "gemini".equals(provider) ? geminiClient : openAiClient;
        if (selectedKey.isBlank()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("savedMessage", userMessage);
            result.put("error", "The " + provider + " API key is not configured on Dreamoria yet. Add " + ("gemini".equals(provider) ? "GEMINI_API_KEY" : "OPENAI_API_KEY") + " in Render Environment.");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
        }

        try {
            List<RoleplayMessage> history = messages.findBySessionIdOrderByCreatedAtAsc(id);
            List<Map<String, String>> promptMessages = new ArrayList<>();
            promptMessages.add(Map.of("role", "system", "content", buildCharacterPrompt(character, session)));
            int start = Math.max(0, history.size() - 24);
            for (int i = start; i < history.size(); i++) {
                RoleplayMessage item = history.get(i);
                String role = "ASSISTANT".equals(item.getRole()) ? "assistant" : "user";
                promptMessages.add(Map.of("role", role, "content", item.getContent()));
            }

            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", selectedModel);
            request.put("messages", promptMessages);
            request.put("temperature", 0.85);
            JsonNode response = selectedClient.post()
                    .uri("chat/completions")
                    .header("Authorization", "Bearer " + selectedKey)
                    .header("Content-Type", "application/json")
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);

            String reply = response == null ? "" : response.path("choices").path(0).path("message").path("content").asText("").trim();
            if (reply.isBlank()) throw new IllegalStateException("AI provider returned an empty reply.");

            RoleplayMessage assistantMessage = messages.save(new RoleplayMessage(id, "ASSISTANT", reply));
            session.setStatus("ACTIVE");
            session.touch();
            sessions.save(session);
            return ResponseEntity.ok(Map.of("userMessage", userMessage, "assistantMessage", assistantMessage));
        } catch (RestClientException | IllegalStateException ex) {
            String diagnostic = ex instanceof HttpStatusCodeException http
                    ? "HTTP " + http.getStatusCode().value() + (http.getResponseBodyAsString().isBlank() ? "" : ": " + safeProviderError(http.getResponseBodyAsString()))
                    : ex.getClass().getSimpleName() + ": " + safe(ex.getMessage());
            log.warn("Roleplay AI request failed for provider {}: {}", provider, diagnostic);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("savedMessage", userMessage);
            result.put("error", "Your message is saved, but " + provider + " could not reply (" + diagnostic + "). Check the provider key/model and try again.");
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(result);
        }
    }

    private String buildCharacterPrompt(CharacterProfile c, RoleplaySession s) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are roleplaying as ").append(safe(c.getName())).append(" in Dreamoria. ")
              .append("Stay in character, maintain continuity, respond naturally, and do not describe yourself as an AI. ")
              .append("Use first-person dialogue and vivid but concise scene narration where appropriate. ")
              .append("Never control the user's character, thoughts, or decisions. ");
        append(prompt, "Role", c.getRole());
        append(prompt, "Personality", c.getPersonality());
        append(prompt, "Biography", c.getBio());
        append(prompt, "Backstory", c.getBackstory());
        append(prompt, "Abilities", c.getAbilities());
        append(prompt, "Traits", c.getTraits());
        append(prompt, "World setting", c.getSetting());
        append(prompt, "Scenario", s.getScenario());
        prompt.append("\nKeep replies engaging, usually 1–3 short paragraphs. Match the user's language.");
        return prompt.toString();
    }

    private void append(StringBuilder b, String label, String value) {
        if (value != null && !value.isBlank()) b.append("\n").append(label).append(": ").append(value);
    }
    private String withTrailingSlash(String value) {
        String base = value == null ? "" : value.trim();
        if (base.isBlank()) throw new IllegalArgumentException("AI provider base URL is missing.");
        return base.endsWith("/") ? base : base + "/";
    }
    private String safe(String value) { return value == null || value.isBlank() ? "the character" : value; }
    private String safeProviderError(String value) {
        String cleaned = value == null ? "" : value.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s{2,}", " ").trim();
        return cleaned.length() > 500 ? cleaned.substring(0, 500) : cleaned;
    }
    private String string(Object value) { return value == null ? "" : String.valueOf(value).trim(); }
    private Long number(Object value) {
        try { return value == null ? null : Long.valueOf(String.valueOf(value)); }
        catch (NumberFormatException ex) { return null; }
    }
}