package com.dreamoria.controller;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.model.RoleplayMessage;
import com.dreamoria.model.RoleplaySession;
import com.dreamoria.model.RoleplayTrail;
import com.dreamoria.repo.CharacterRepository;
import com.dreamoria.repo.RoleplayMessageRepository;
import com.dreamoria.repo.RoleplaySessionRepository;
import com.dreamoria.repo.RoleplayTrailRepository;
import com.dreamoria.repo.RoleplayFeatureStateRepository;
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
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/roleplay")
@CrossOrigin(origins = "*")
public class RoleplayController {
    private static final Logger log = LoggerFactory.getLogger(RoleplayController.class);
    private final CharacterRepository characters;
    private final RoleplaySessionRepository sessions;
    private final RoleplayMessageRepository messages;
    private final RoleplayTrailRepository trails;
    private final RoleplayFeatureStateRepository featureStates;
    private final RestClient geminiClient;
    private final RestClient groqClient;
    private final RestClient openRouterClient;
    private final RestClient ollamaClient;
    private final String geminiApiKey;
    private final String groqApiKey;
    private final String openRouterApiKey;
    private final String geminiModel;
    private final String groqModel;
    private final String openRouterModel;
    private final String ollamaModel;

    public RoleplayController(
            CharacterRepository characters,
            RoleplaySessionRepository sessions,
            RoleplayMessageRepository messages,
            RoleplayTrailRepository trails,
            RoleplayFeatureStateRepository featureStates,
            @Value("${dreamoria.ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/openai}") String geminiBaseUrl,
            @Value("${dreamoria.ai.gemini.api-key:}") String geminiApiKey,
            @Value("${dreamoria.ai.gemini.model:gemini-2.5-flash}") String geminiModel,
            @Value("${dreamoria.ai.groq.base-url:https://api.groq.com/openai/v1}") String groqBaseUrl,
            @Value("${dreamoria.ai.groq.api-key:}") String groqApiKey,
            @Value("${dreamoria.ai.groq.model:llama-3.3-70b-versatile}") String groqModel,
            @Value("${dreamoria.ai.openrouter.base-url:https://openrouter.ai/api/v1}") String openRouterBaseUrl,
            @Value("${dreamoria.ai.openrouter.api-key:}") String openRouterApiKey,
            @Value("${dreamoria.ai.openrouter.model:openrouter/free}") String openRouterModel,
            @Value("${dreamoria.ai.ollama.base-url:http://localhost:11434/v1}") String ollamaBaseUrl,
            @Value("${dreamoria.ai.ollama.model:llama3.2}") String ollamaModel) {
        this.characters = characters;
        this.sessions = sessions;
        this.messages = messages;
        this.trails = trails;
        this.featureStates = featureStates;
        this.geminiApiKey = cleanKey(geminiApiKey);
        this.groqApiKey = cleanKey(groqApiKey);
        this.openRouterApiKey = cleanKey(openRouterApiKey);
        this.geminiModel = geminiModel;
        this.groqModel = groqModel;
        this.openRouterModel = openRouterModel;
        this.ollamaModel = ollamaModel;
        this.geminiClient = RestClient.builder().baseUrl(withTrailingSlash(geminiBaseUrl)).build();
        this.groqClient = RestClient.builder().baseUrl(withTrailingSlash(groqBaseUrl)).build();
        this.openRouterClient = RestClient.builder().baseUrl(withTrailingSlash(openRouterBaseUrl)).build();
        this.ollamaClient = RestClient.builder().baseUrl(withTrailingSlash(ollamaBaseUrl)).build();
    }

    @GetMapping("/ai-config")
    public Map<String, Object> aiConfig() {
        return Map.of(
            "defaultProvider", "gemini",
            "providers", Map.of(
                "gemini", Map.of("configured", !geminiApiKey.isBlank(), "model", geminiModel, "keyRequired", true),
                "groq", Map.of("configured", !groqApiKey.isBlank(), "model", groqModel, "keyRequired", true),
                "openrouter", Map.of("configured", !openRouterApiKey.isBlank(), "model", openRouterModel, "keyRequired", true),
                "ollama", Map.of("configured", true, "model", ollamaModel, "keyRequired", false, "local", true)
            ),
            "ollamaNote", "Ollama must be running on the same machine as the Dreamoria backend."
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
        if (scenario.length() > 20000) return ResponseEntity.badRequest().body(Map.of("error", "Room scenario is too long (maximum 20,000 characters)."));

        RoleplaySession session = new RoleplaySession();
        session.setCharacterId(characterId);
        session.setTitle(title);
        session.setScenario(scenario);
        String requestedRoomType = string(body.get("roomType"));
        session.setRoomType(requestedRoomType.isBlank() ? "Lounge" : requestedRoomType.substring(0, Math.min(120, requestedRoomType.length())));
        String customRoomName = string(body.get("customRoomName"));
        session.setCustomRoomName("Custom Room".equalsIgnoreCase(session.getRoomType()) ? customRoomName.substring(0, Math.min(100, customRoomName.length())) : null);
        String scene = string(body.get("scene"));
        session.setScene(scene.isBlank() ? null : scene.substring(0, Math.min(180, scene.length())));
        Object castValue = body.get("characterIds");
        if (castValue instanceof Collection<?> cast) {
            LinkedHashSet<Long> ids = new LinkedHashSet<>();
            ids.add(characterId);
            for (Object item : cast) { Long castId = number(item); if (castId != null && characters.existsById(castId)) ids.add(castId); }
            session.setCastCharacterIds(ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
        } else session.setCastCharacterIds(String.valueOf(characterId));
        return ResponseEntity.status(HttpStatus.CREATED).body(sessions.save(session));
    }

    @PutMapping("/sessions/{id}")
    public ResponseEntity<?> updateSession(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();

        RoleplaySession session = found.get();
        Long characterId = number(body.get("characterId"));
        if (characterId == null || !characters.existsById(characterId))
            return ResponseEntity.badRequest().body(Map.of("error", "Choose a valid primary room character."));

        String title = string(body.get("title"));
        if (title.isBlank()) title = "Roleplay Room";
        if (title.length() > 180) title = title.substring(0, 180);

        String scenario = string(body.get("scenario"));
        if (scenario.length() > 20000)
            return ResponseEntity.badRequest().body(Map.of("error", "Room scenario is too long (maximum 20,000 characters)."));

        // Keep the user's separately saved player-character metadata/profile intact.
        String oldScenario = safeText(session.getScenario());
        int playerMetaAt = oldScenario.indexOf("[DREAMORIA_PLAYER_META]");
        if (playerMetaAt >= 0 && !scenario.contains("[DREAMORIA_PLAYER_META]")) {
            String playerProfile = oldScenario.substring(playerMetaAt).trim();
            scenario = (scenario.isBlank() ? "" : scenario + "\n\n") + playerProfile;
        }

        LinkedHashSet<Long> castIds = new LinkedHashSet<>();
        castIds.add(characterId);
        Object castValue = body.get("characterIds");
        if (castValue instanceof Collection<?> cast) {
            for (Object item : cast) {
                Long castId = number(item);
                if (castId != null && characters.existsById(castId)) castIds.add(castId);
            }
        }
        session.setCharacterId(characterId);
        session.setTitle(title);
        session.setScenario(scenario);
        String requestedRoomType = string(body.get("roomType"));
        if (!requestedRoomType.isBlank()) session.setRoomType(requestedRoomType.substring(0, Math.min(120, requestedRoomType.length())));
        String customRoomName = string(body.get("customRoomName"));
        if ("Custom Room".equalsIgnoreCase(session.getRoomType())) session.setCustomRoomName(customRoomName.substring(0, Math.min(100, customRoomName.length())));
        else session.setCustomRoomName(null);
        if (body.containsKey("scene")) { String scene = string(body.get("scene")); session.setScene(scene.isBlank() ? null : scene.substring(0, Math.min(180, scene.length()))); }
        else if (session.getRoomType() == null || session.getRoomType().isBlank()) {
            String marker = "[DREAMORIA_ROOM_TYPE]";
            int markerAt = scenario.indexOf(marker);
            String legacyType = markerAt >= 0 ? scenario.substring(markerAt + marker.length()).split("\\R", 2)[0].trim() : "";
            session.setRoomType(legacyType.isBlank() ? "Lounge" : legacyType.substring(0, Math.min(120, legacyType.length())));
        }
        session.setCastCharacterIds(castIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
        session.touch();
        return ResponseEntity.ok(sessions.save(session));
    }

    @GetMapping("/sessions/{id}/studio")
    public ResponseEntity<?> getStudioSettings(@PathVariable Long id) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        RoleplaySession room = found.get();
        CharacterProfile character = characters.findById(room.getCharacterId()).orElse(null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("roomSettings", parseStudioJson(room.getStudioSettings()));
        result.put("characterSettings", character == null ? Map.of() : parseStudioJson(character.getStudioSettings()));
        return ResponseEntity.ok(result);
    }

    @PutMapping("/sessions/{id}/studio")
    public ResponseEntity<?> saveStudioSettings(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        String target = string(body.get("target"));
        Object settings = body.get("settings");
        if (!(settings instanceof Map<?, ?>)) return ResponseEntity.badRequest().body(Map.of("error", "Studio settings are required."));
        try {
            String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(settings);
            if (json.length() > 5_500_000) return ResponseEntity.badRequest().body(Map.of("error", "Wallpaper/settings are too large. Please use an image under 3 MB."));
            RoleplaySession room = found.get();
            if ("character".equalsIgnoreCase(target)) {
                CharacterProfile character = characters.findById(room.getCharacterId()).orElse(null);
                if (character == null) return ResponseEntity.badRequest().body(Map.of("error", "Room character not found."));
                character.setStudioSettings(json);
                characters.save(character);
            } else {
                room.setStudioSettings(json);
                room.touch();
                sessions.save(room);
            }
            return ResponseEntity.ok(Map.of("saved", true, "target", "character".equalsIgnoreCase(target) ? "character" : "room"));
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", "Could not save Chat Studio settings."));
        }
    }

    private Map<String, Object> parseStudioJson(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            log.warn("Could not parse saved Chat Studio settings", ex);
            return Map.of();
        }
    }

    @PutMapping("/sessions/{id}/player-character")
    public ResponseEntity<?> updatePlayerCharacter(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        RoleplaySession session = found.get();
        Long characterId = number(body.get("characterId"));
        CharacterProfile player = characterId == null ? null : characters.findById(characterId).orElse(null);
        if (characterId != null && player == null)
            return ResponseEntity.badRequest().body(Map.of("error", "Selected player character was not found."));
        String customPersona = string(body.get("customPersona"));
        if (customPersona.length() > 3000)
            return ResponseEntity.badRequest().body(Map.of("error", "Custom persona must be under 3,000 characters."));
        String scenario = safeText(session.getScenario());
        String marker = "[DREAMORIA_PLAYER_META]";
        int markerAt = scenario.indexOf(marker);
        if (markerAt >= 0) scenario = scenario.substring(0, markerAt).trim();
        if (player != null || !customPersona.isBlank()) {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("id", player == null ? null : player.getId());
            meta.put("name", player == null ? customPersona.split("[,\\n]")[0].trim() : safeText(player.getName()));
            meta.put("image", player == null ? "" : safeText(player.getImage()));
            meta.put("icon", player == null ? "✧" : safeText(player.getIcon()));
            meta.put("role", player == null ? "Player" : safeText(player.getRole()));
            try {
                String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(meta);
                StringBuilder profile = new StringBuilder();
                if (player != null) {
                    profile.append("USER-PLAYED CHARACTER (the user controls this character; never write their dialogue, actions, thoughts, or decisions): ")
                        .append(safeText(player.getName())).append(". Role: ").append(safeText(player.getRole()))
                        .append(". Bio: ").append(safeText(player.getBio())).append(". Personality: ").append(safeText(player.getPersonality()))
                        .append(". Backstory: ").append(safeText(player.getBackstory())).append(". Traits: ").append(safeText(player.getTraits()))
                        .append(". Abilities: ").append(safeText(player.getAbilities()));
                }
                if (!customPersona.isBlank()) {
                    if (profile.length() > 0) profile.append("\n");
                    profile.append("USER-PLAYED CHARACTER / PERSONA (the user controls this role; never decide their actions, words, thoughts, or choices): ").append(customPersona);
                }
                scenario = (scenario.isBlank() ? "" : scenario + "\n\n") + marker + json + "\n[PLAYER CHARACTER PROFILE]\n" + profile;
            } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Could not save player character."));
            }
        }
        session.setScenario(scenario);
        session.touch();
        return ResponseEntity.ok(sessions.save(session));
    }

    @GetMapping("/sessions/{id}/messages")
    public ResponseEntity<?> getMessages(@PathVariable Long id) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(messages.findBySessionIdOrderByCreatedAtAsc(id));
    }

    @PostMapping("/sessions/{id}/manual-message")
    public ResponseEntity<?> addManualMessage(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        String content = string(body.get("content"));
        if (content.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty."));
        if (content.length() > 8000) return ResponseEntity.badRequest().body(Map.of("error", "Message is too long (maximum 8,000 characters)."));
        String role = "ASSISTANT".equalsIgnoreCase(string(body.get("role"))) ? "ASSISTANT" : "USER";
        RoleplaySession session = found.get();
        if ("ASSISTANT".equals(role)) {
            LinkedHashSet<Long> cast = new LinkedHashSet<>();
            if (session.getCharacterId() != null) cast.add(session.getCharacterId());
            if (session.getCastCharacterIds() != null) for (String raw : session.getCastCharacterIds().split(",")) {
                Long castId = number(raw); if (castId != null) cast.add(castId);
            }
            Long requested = number(body.get("speakerCharacterId"));
            Long chosen = requested != null && cast.contains(requested) ? requested : session.getCharacterId();
            CharacterProfile speaker = chosen == null ? null : characters.findById(chosen).orElse(null);
            if (speaker == null) return ResponseEntity.badRequest().body(Map.of("error", "Choose a character assigned to this room."));
            content = "[[DREAMORIA_SPEAKER:" + speaker.getId() + "]] " + content;
        }
        RoleplayMessage saved = messages.save(new RoleplayMessage(id, role, content));
        session.setStatus("ACTIVE"); session.touch(); sessions.save(session);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/sessions/{id}")
    @Transactional
    public ResponseEntity<Void> deleteSession(@PathVariable Long id) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        messages.deleteBySessionId(id);
        trails.deleteBySessionId(id);
        sessions.deleteById(id);
        return ResponseEntity.noContent().build();
    }


    @GetMapping("/sessions/{id}/memory")
    public ResponseEntity<?> getMemory(@PathVariable Long id) {
        return sessions.findById(id).<ResponseEntity<?>>map(s -> ResponseEntity.ok(Map.of(
            "summary", safeText(s.getStorySummary()), "memory", safeText(s.getStoryMemory()),
            "characterIds", safeText(s.getCastCharacterIds())
        ))).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/sessions/{id}/memory")
    public ResponseEntity<?> saveMemory(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        RoleplaySession s = found.get();
        String summary = string(body.get("summary")), memory = string(body.get("memory"));
        if (summary.length() > 12000 || memory.length() > 12000)
            return ResponseEntity.badRequest().body(Map.of("error", "Summary and memory must each be under 12,000 characters."));
        s.setStorySummary(summary); s.setStoryMemory(memory); s.touch();
        return ResponseEntity.ok(sessions.save(s));
    }

    @PostMapping("/generate-plot")
    public ResponseEntity<?> generateRoomPlot(@RequestBody Map<String, Object> body) {
        Long characterId = number(body.get("characterId"));
        CharacterProfile character = characterId == null ? null : characters.findById(characterId).orElse(null);
        if (characterId != null && character == null) return ResponseEntity.badRequest().body(Map.of("error", "Selected character was not found."));
        String provider = normalizeProvider(string(body.get("provider")));
        String roomType = string(body.get("roomType"));
        String customRoomName = string(body.get("customRoomName"));
        String scene = string(body.get("scene"));
        String title = string(body.get("title"));
        String existing = string(body.get("existingScenario"));
        String characterContext = character == null ? "No character selected yet." :
            "Character: " + safe(character.getName()) + "\nRole: " + safe(character.getRole()) +
            "\nPersonality: " + safe(character.getPersonality()) + "\nBio: " + safe(character.getBio()) +
            "\nBackstory: " + safe(character.getBackstory()) + "\nSetting: " + safe(character.getSetting());
        String prompt = "Create a compelling, playable roleplay opening plot for Dreamoria. " +
            "Write 3-6 immersive paragraphs (roughly 180-350 words), in second person for the user-facing setup. " +
            "Establish the world, atmosphere, immediate situation, character motivations, a clear opening conflict or hook, " +
            "and leave the user's character fully in control: never write the user's dialogue, actions, thoughts, or decisions. " +
            "Keep continuity with any supplied existing notes; do not add meta commentary, headings, or markdown. " +
            "\nRoom category: " + roomType + (customRoomName.isBlank() ? "" : " (" + customRoomName + ")") +
            "\nScene/location: " + scene + "\nRoom title: " + title + "\n" + characterContext +
            "\nExisting notes to expand or refine: " + (existing.isBlank() ? "(none)" : existing);
        try {
            String plot = generateText(provider,
                "You are Dreamoria's expert anime, fantasy and slice-of-life roleplay plot writer. Create vivid, coherent, interactive story setups that fit the character and room. Never control the user's persona.",
                prompt);
            return ResponseEntity.ok(Map.of("plot", plot));
        } catch (RestClientException | IllegalStateException ex) {
            log.warn("Room plot generation failed: {}", safeProviderError(ex.getMessage()));
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", safeProviderError(ex.getMessage())));
        }
    }

    @PostMapping("/sessions/{id}/summary")
    public ResponseEntity<?> generateSummary(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Optional<RoleplaySession> found = sessions.findById(id);
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        String provider = normalizeProvider(body.getOrDefault("provider", "gemini"));
        List<RoleplayMessage> history = messages.findBySessionIdOrderByCreatedAtAsc(id);
        if (history.isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Send a few roleplay messages before generating a recap."));
        StringBuilder transcript = new StringBuilder();
        int start = Math.max(0, history.size() - 100);
        for (int i = start; i < history.size(); i++) transcript.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
        try {
            String summary = generateText(provider,
                "You are a continuity editor for an ongoing roleplay. Create a concise recap with current situation, key events in order, character relationships and changes, unresolved conflicts, current location and where the scene paused. Do not invent facts. Use the conversation language. Return only the recap.",
                transcript.toString());
            RoleplaySession s = found.get(); s.setStorySummary(summary); s.touch(); sessions.save(s);
            return ResponseEntity.ok(Map.of("summary", summary));
        } catch (RuntimeException ex) { return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", safe(ex.getMessage()))); }
    }

    @PostMapping("/sessions/{id}/branches")
    public ResponseEntity<?> suggestBranches(@PathVariable Long id, @RequestBody Map<String, String> body) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        String provider = normalizeProvider(body.getOrDefault("provider", "gemini"));
        List<RoleplayMessage> history = messages.findBySessionIdOrderByCreatedAtAsc(id);
        StringBuilder transcript = new StringBuilder();
        int start = Math.max(0, history.size() - 18);
        for (int i = start; i < history.size(); i++) transcript.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
        try {
            String answer = generateText(provider,
                "Suggest exactly 3 distinct next actions for the USER in this roleplay. Each must be short, actionable, preserve continuity, and lead to a different story direction. Return only a JSON array of 3 strings, no markdown.",
                transcript.toString());
            String cleanAnswer = answer.replaceAll("^\\s*\\`\\`\\`(?:json)?\\s*", "").replaceAll("\\s*\\`\\`\\`\\s*$", "").trim();
            JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(cleanAnswer);
            List<String> choices = new ArrayList<>();
            if (json.isArray()) for (JsonNode item : json) if (item.isTextual() && !item.asText().isBlank()) choices.add(item.asText());
            if (choices.size() != 3) throw new IllegalStateException("The AI did not return three valid story choices. Try again.");
            return ResponseEntity.ok(Map.of("choices", choices));
        } catch (Exception ex) { return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", safe(ex.getMessage()))); }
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

        List<CharacterProfile> replyCast = new ArrayList<>();
        replyCast.add(character);
        if (session.getCastCharacterIds() != null) for (String raw : session.getCastCharacterIds().split(",")) {
            Long castId = number(raw);
            if (castId != null && replyCast.stream().noneMatch(x -> castId.equals(x.getId()))) characters.findById(castId).ifPresent(replyCast::add);
        }
        if (replyCast.isEmpty()) return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "No AI characters are assigned to this room."));
        String requestedSpeaker = string(body.get("speakerCharacterId"));
        CharacterProfile replySpeaker = null;
        if (!requestedSpeaker.isBlank() && !"random".equalsIgnoreCase(requestedSpeaker)) {
            Long requestedId = number(requestedSpeaker);
            replySpeaker = replyCast.stream().filter(x -> requestedId != null && requestedId.equals(x.getId())).findFirst().orElse(null);
            if (replySpeaker == null) return ResponseEntity.badRequest().body(Map.of("error", "Choose a character assigned to this roleplay room."));
        } else { replySpeaker = replyCast.get(new Random().nextInt(replyCast.size())); }

        RoleplayMessage userMessage = messages.save(new RoleplayMessage(id, "USER", content));
        session.touch();
        sessions.save(session);
        String provider = normalizeProvider(body.getOrDefault("provider", "gemini"));
        String selectedKey = apiKeyFor(provider);
        String selectedModel = modelFor(provider);
        RestClient selectedClient = clientFor(provider);
        if (requiresApiKey(provider) && selectedKey.isBlank()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("savedMessage", userMessage);
            result.put("error", "The " + provider + " API key is not configured. Add " + environmentKeyFor(provider) + " to Dreamoria's environment variables.");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
        }

        try {
            List<RoleplayMessage> history = messages.findBySessionIdOrderByCreatedAtAsc(id);
            List<Map<String, String>> promptMessages = new ArrayList<>();
            promptMessages.add(Map.of("role", "system", "content", buildCharacterPrompt(character, session, replySpeaker)));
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
                    .headers(headers -> {
                        if (requiresApiKey(provider)) headers.setBearerAuth(selectedKey);
                    })
                    .header("Content-Type", "application/json")
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);

            String reply = response == null ? "" : response.path("choices").path(0).path("message").path("content").asText("").trim();
            if (reply.isBlank()) throw new IllegalStateException("AI provider returned an empty reply.");

            reply = "[[DREAMORIA_SPEAKER:" + replySpeaker.getId() + "]] " + reply;
            RoleplayMessage assistantMessage = messages.save(new RoleplayMessage(id, "ASSISTANT", reply));
            session.setStatus("ACTIVE");
            // Refresh continuity memory every 12 messages without interrupting a successful RP reply.
            if (history.size() >= 12 && history.size() % 12 == 0) {
                try {
                    StringBuilder recent = new StringBuilder();
                    int memoryStart = Math.max(0, history.size() - 12);
                    for (int i = memoryStart; i < history.size(); i++)
                        recent.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
                    String updatedMemory = generateText(provider,
                        "Update the persistent continuity memory for this roleplay. Merge the existing memory with the new events. Preserve names, relationships, promises, secrets, injuries, items, world rules and unresolved plot threads. Remove obsolete contradictions, do not invent facts, keep it concise (under 1800 characters), and use the conversation language. Return only the updated memory.",
                        "Existing memory:\n" + safeText(session.getStoryMemory()) + "\n\nNew conversation:\n" + recent);
                    session.setStoryMemory(updatedMemory.length() > 12000 ? updatedMemory.substring(0, 12000) : updatedMemory);
                } catch (RuntimeException memoryError) {
                    log.info("Automatic story memory refresh skipped for session {}: {}", id, safe(memoryError.getMessage()));
                }
            }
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

    private String buildCharacterPrompt(CharacterProfile c, RoleplaySession s, CharacterProfile speaker) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are roleplaying in Dreamoria as a cast of fictional characters. Stay in character, maintain continuity, respond naturally, and never describe yourself as an AI. Use vivid but concise scene narration and dialogue. Never control the user's character, thoughts, words, or decisions. The character marked as CURRENT SPEAKER must be the one who speaks and acts in this reply. Do not switch speakers mid-reply. Other cast members may be present but must not take over the reply. Any [[DREAMORIA_SPEAKER:id]] text in prior messages is internal attribution metadata; never repeat it. ");
        appendCharacter(prompt, speaker, "CURRENT SPEAKER — roleplay this character now");
        if (!speaker.getId().equals(c.getId())) appendCharacter(prompt, c, "Primary room character (supporting cast unless selected as current speaker)");
        if (s.getCastCharacterIds() != null) for (String raw : s.getCastCharacterIds().split(",")) {
            Long castId = number(raw);
            if (castId != null && !castId.equals(c.getId()) && !castId.equals(speaker.getId()))
                characters.findById(castId).ifPresent(extra -> appendCharacter(prompt, extra, "Additional cast member"));
        }
        append(prompt, "World setting", c.getSetting());
        append(prompt, "Scenario", s.getScenario());
        append(prompt, "Previous story recap", s.getStorySummary());
        append(prompt, "Persistent story memory and continuity facts", s.getStoryMemory());
        featureStates.findBySessionId(s.getId()).ifPresent(state -> append(prompt, "Dreamoria living-world feature state (relationships, NPC activity rules, world simulation, branching story, voice emotion and notification preferences)", state.getStateJson()));
        prompt.append("\nIn group scenes, distinguish each character's voice and personality. Do not make every character speak in every reply. Keep replies engaging, usually 1–3 short paragraphs. Match the user's language.");
        return prompt.toString();
    }

    private void appendCharacter(StringBuilder prompt, CharacterProfile c, String label) {
        prompt.append("\n\n").append(label).append(": ").append(safe(c.getName()));
        append(prompt, "Role", c.getRole()); append(prompt, "Personality", c.getPersonality());
        append(prompt, "Biography", c.getBio()); append(prompt, "Backstory", c.getBackstory());
        append(prompt, "Abilities", c.getAbilities()); append(prompt, "Traits", c.getTraits());
    }

    private String generateText(String provider, String system, String user) {
        String key = apiKeyFor(provider);
        if (requiresApiKey(provider) && key.isBlank())
            throw new IllegalStateException(provider + " API key is not configured. Add " + environmentKeyFor(provider) + ".");
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", modelFor(provider)); request.put("temperature", 0.65);
        request.put("messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
        JsonNode response = clientFor(provider).post().uri("chat/completions")
            .headers(headers -> { if (requiresApiKey(provider)) headers.setBearerAuth(key); })
            .header("Content-Type", "application/json")
            .body(request).retrieve().body(JsonNode.class);
        String result = response == null ? "" : response.path("choices").path(0).path("message").path("content").asText("").trim();
        if (result.isBlank()) throw new IllegalStateException("AI provider returned an empty response.");
        return result;
    }

    private String normalizeProvider(String value) {
        String provider = value == null ? "gemini" : value.trim().toLowerCase(Locale.ROOT);
        return Set.of("gemini", "groq", "openrouter", "ollama").contains(provider) ? provider : "gemini";
    }
    private String apiKeyFor(String provider) {
        return switch (provider) { case "groq" -> groqApiKey; case "openrouter" -> openRouterApiKey; case "gemini" -> geminiApiKey; default -> ""; };
    }
    private String modelFor(String provider) {
        return switch (provider) { case "groq" -> groqModel; case "openrouter" -> openRouterModel; case "ollama" -> ollamaModel; default -> geminiModel; };
    }
    private RestClient clientFor(String provider) {
        return switch (provider) { case "groq" -> groqClient; case "openrouter" -> openRouterClient; case "ollama" -> ollamaClient; default -> geminiClient; };
    }
    private boolean requiresApiKey(String provider) { return !"ollama".equals(provider); }
    private String environmentKeyFor(String provider) {
        return switch (provider) { case "groq" -> "GROQ_API_KEY"; case "openrouter" -> "OPENROUTER_API_KEY"; default -> "GEMINI_API_KEY"; };
    }
    private String cleanKey(String value) { return value == null ? "" : value.trim(); }

    private String safeText(String value) { return value == null ? "" : value; }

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