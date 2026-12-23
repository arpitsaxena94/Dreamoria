package com.dreamoria.controller;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.model.RoleplayMessage;
import com.dreamoria.model.RoleplaySession;
import com.dreamoria.model.RoleplayTrail;
import com.dreamoria.model.RoleplayRelationship;
import com.dreamoria.model.RoleplayWorldState;
import com.dreamoria.model.RoleplayStoryBranch;
import com.dreamoria.model.PilluRoleplayNotification;
import com.dreamoria.repo.CharacterRepository;
import com.dreamoria.repo.RoleplayMessageRepository;
import com.dreamoria.repo.RoleplaySessionRepository;
import com.dreamoria.repo.RoleplayTrailRepository;
import com.dreamoria.repo.RoleplayRelationshipRepository;
import com.dreamoria.repo.RoleplayWorldStateRepository;
import com.dreamoria.repo.RoleplayStoryBranchRepository;
import com.dreamoria.repo.PilluRoleplayNotificationRepository;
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
    private final RoleplayRelationshipRepository relationships;
    private final RoleplayWorldStateRepository worldStates;
    private final RoleplayStoryBranchRepository storyBranches;
    private final PilluRoleplayNotificationRepository pilluNotifications;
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
            RoleplayRelationshipRepository relationships,
            RoleplayWorldStateRepository worldStates,
            RoleplayStoryBranchRepository storyBranches,
            PilluRoleplayNotificationRepository pilluNotifications,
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
        this.relationships = relationships;
        this.worldStates = worldStates;
        this.storyBranches = storyBranches;
        this.pilluNotifications = pilluNotifications;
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
        if ("USER".equals(role)) {
            Long playerCharacterId = number(body.get("playerCharacterId"));
            if (playerCharacterId != null) {
                if (characters.findById(playerCharacterId).isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Selected player character was not found."));
                content = "[[DREAMORIA_PLAYER:" + playerCharacterId + "]] " + content;
            }
        }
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
        relationships.deleteBySessionId(id);
        worldStates.deleteBySessionId(id);
        storyBranches.deleteBySessionId(id);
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
        Long playerCharacterId = number(body.get("playerCharacterId"));
        if (playerCharacterId != null) {
            if (characters.findById(playerCharacterId).isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Selected player character was not found."));
            content = "[[DREAMORIA_PLAYER:" + playerCharacterId + "]] " + content;
        }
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
                String historyContent = item.getContent().replaceFirst("^\\[\\[DREAMORIA_PLAYER:\\d+\\]\\]\\s*", "");
                promptMessages.add(Map.of("role", role, "content", historyContent));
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
            pilluNotifications.save(new PilluRoleplayNotification(id, replySpeaker.getId(), safe(replySpeaker.getName()),
                "Your Dreamoria character replied", reply.replaceFirst("^\\[\\[DREAMORIA_SPEAKER:\\d+\\]\\]\\s*", "").substring(0, Math.min(220, reply.replaceFirst("^\\[\\[DREAMORIA_SPEAKER:\\d+\\]\\]\\s*", "").length())),
                "ROLEPLAY_REPLY"));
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

    @GetMapping("/sessions/{id}/relationships")
    public ResponseEntity<?> getRelationships(@PathVariable Long id) {
        Optional<RoleplaySession> found=sessions.findById(id); if(found.isEmpty()) return ResponseEntity.notFound().build();
        RoleplaySession room=found.get();
        LinkedHashSet<Long> ids=new LinkedHashSet<>(); if(room.getCharacterId()!=null)ids.add(room.getCharacterId());
        if(room.getCastCharacterIds()!=null)for(String raw:room.getCastCharacterIds().split(",")){Long cid=number(raw);if(cid!=null)ids.add(cid);}
        List<RoleplayRelationship> rows=relationships.findBySessionIdOrderByCharacterNameAsc(id);
        Set<Long> known=new HashSet<>();for(RoleplayRelationship row:rows)known.add(row.getCharacterId());
        for(Long cid:ids)if(!known.contains(cid)){CharacterProfile cp=characters.findById(cid).orElse(null);if(cp!=null){RoleplayRelationship row=new RoleplayRelationship();row.setSessionId(id);row.setCharacterId(cid);row.setCharacterName(cp.getName());rows.add(relationships.save(row));}}
        return ResponseEntity.ok(rows);
    }

    @PutMapping("/sessions/{id}/relationships")
    public ResponseEntity<?> saveRelationships(@PathVariable Long id,@RequestBody Map<String,Object> body) {
        Optional<RoleplaySession> found=sessions.findById(id);if(found.isEmpty())return ResponseEntity.notFound().build();
        Object rawRows=body.get("relationships");if(!(rawRows instanceof List<?> list))return ResponseEntity.badRequest().body(Map.of("error","Relationships list is required."));
        RoleplaySession room=found.get();Set<Long> allowed=new HashSet<>();if(room.getCharacterId()!=null)allowed.add(room.getCharacterId());
        if(room.getCastCharacterIds()!=null)for(String raw:room.getCastCharacterIds().split(",")){Long cid=number(raw);if(cid!=null)allowed.add(cid);}
        for(Object item:list){if(!(item instanceof Map<?,?> row))continue;Long cid=number(row.get("characterId"));if(cid==null||!allowed.contains(cid))continue;
            CharacterProfile cp=characters.findById(cid).orElse(null);if(cp==null)continue;
            RoleplayRelationship rel=relationships.findBySessionIdAndCharacterId(id,cid).orElseGet(RoleplayRelationship::new);
            rel.setSessionId(id);rel.setCharacterId(cid);rel.setCharacterName(cp.getName());
            rel.setBondType(string(row.get("bondType")).isBlank()?"ACQUAINTANCE":string(row.get("bondType")));
            rel.setTrust(intValue(row.get("trust")));rel.setAffection(intValue(row.get("affection")));
            rel.setFriendship(intValue(row.get("friendship")));rel.setRivalry(intValue(row.get("rivalry")));
            String notes=string(row.get("notes"));rel.setNotes(notes.length()>4000?notes.substring(0,4000):notes);relationships.save(rel);
        }
        return ResponseEntity.ok(relationships.findBySessionIdOrderByCharacterNameAsc(id));
    }

    @PostMapping("/sessions/{id}/relationships/analyze")
    public ResponseEntity<?> analyzeRelationships(@PathVariable Long id,@RequestBody Map<String,String> body) {
        Optional<RoleplaySession> found=sessions.findById(id);if(found.isEmpty())return ResponseEntity.notFound().build();
        RoleplaySession room=found.get();String provider=normalizeProvider(body.getOrDefault("provider","gemini"));
        LinkedHashSet<Long> ids=new LinkedHashSet<>();if(room.getCharacterId()!=null)ids.add(room.getCharacterId());
        if(room.getCastCharacterIds()!=null)for(String raw:room.getCastCharacterIds().split(",")){Long cid=number(raw);if(cid!=null)ids.add(cid);}
        String roster=ids.stream().map(cid->characters.findById(cid).map(cp->cid+" | "+safe(cp.getName())+" | "+safe(cp.getPersonality())).orElse("")).filter(x->!x.isBlank()).collect(java.util.stream.Collectors.joining("\n"));
        List<RoleplayMessage> history=messages.findBySessionIdOrderByCreatedAtAsc(id);StringBuilder recent=new StringBuilder();
        for(int i=Math.max(0,history.size()-30);i<history.size();i++)recent.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
        try{
            String output=generateText(provider,
                "Analyze only the supplied roleplay evidence. Return ONLY a valid JSON array, one object per listed AI character, with keys characterId, bondType, trust, affection, friendship, rivalry, notes. Scores must be integers 0-100. Do not invent off-screen events; use conservative starting scores when evidence is limited. Notes should capture shared memories, promises, conflict and emotional changes in 1-3 concise sentences.",
                "CAST:\n"+roster+"\nEXISTING RELATIONSHIPS:\n"+relationships.findBySessionIdOrderByCharacterNameAsc(id).stream().map(x->x.getCharacterName()+": "+x.getBondType()+"; trust "+x.getTrust()+"; affection "+x.getAffection()+"; notes "+x.getNotes()).collect(java.util.stream.Collectors.joining("\n"))+"\nRECENT ROLEPLAY:\n"+recent);
            String json=output.replaceFirst("^\\s*```(?:json)?\\s*","").replaceFirst("\\s*```\\s*$","").trim();
            com.fasterxml.jackson.databind.JsonNode array=new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
            if(!array.isArray())throw new IllegalStateException("AI relationship response was not a JSON array.");
            for(com.fasterxml.jackson.databind.JsonNode item:array){
                Long cid=number(item.path("characterId").asText());if(cid==null||!ids.contains(cid))continue;
                CharacterProfile cp=characters.findById(cid).orElse(null);if(cp==null)continue;
                RoleplayRelationship rel=relationships.findBySessionIdAndCharacterId(id,cid).orElseGet(RoleplayRelationship::new);
                rel.setSessionId(id);rel.setCharacterId(cid);rel.setCharacterName(cp.getName());
                rel.setBondType(limit(item.path("bondType").asText("ACQUAINTANCE"),40));
                rel.setTrust(item.path("trust").asInt(0));rel.setAffection(item.path("affection").asInt(0));
                rel.setFriendship(item.path("friendship").asInt(0));rel.setRivalry(item.path("rivalry").asInt(0));
                rel.setNotes(limit(item.path("notes").asText(""),4000));relationships.save(rel);
            }
            return ResponseEntity.ok(relationships.findBySessionIdOrderByCharacterNameAsc(id));
        }catch(RuntimeException ex){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error",safeProviderError(ex.getMessage())));}
        catch(Exception ex){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error","AI returned an invalid relationship update. Try again."));}
    }

    @GetMapping("/sessions/{id}/world")
    public ResponseEntity<?> getWorld(@PathVariable Long id) {
        if(!sessions.existsById(id))return ResponseEntity.notFound().build();
        RoleplayWorldState state=worldStates.findBySessionId(id).orElseGet(()->{RoleplayWorldState fresh=new RoleplayWorldState();fresh.setSessionId(id);RoleplaySession room=sessions.findById(id).orElseThrow();fresh.setLocation(safeText(room.getScene()));return worldStates.save(fresh);});
        return ResponseEntity.ok(state);
    }

    @PutMapping("/sessions/{id}/world")
    public ResponseEntity<?> saveWorld(@PathVariable Long id,@RequestBody Map<String,String> body) {
        if(!sessions.existsById(id))return ResponseEntity.notFound().build();
        RoleplayWorldState state=worldStates.findBySessionId(id).orElseGet(()->{RoleplayWorldState fresh=new RoleplayWorldState();fresh.setSessionId(id);return fresh;});
        state.setWorldDay(limit(body.get("worldDay"),80));state.setTimeOfDay(limit(body.get("timeOfDay"),60));
        state.setWeather(limit(body.get("weather"),80));state.setSeason(limit(body.get("season"),60));
        state.setLocation(limit(body.get("location"),180));state.setWorldNotes(limit(body.get("worldNotes"),6000));
        return ResponseEntity.ok(worldStates.save(state));
    }

    @PostMapping("/sessions/{id}/npc-activity")
    public ResponseEntity<?> generateNpcActivity(@PathVariable Long id,@RequestBody Map<String,String> body) {
        Optional<RoleplaySession> found=sessions.findById(id);if(found.isEmpty())return ResponseEntity.notFound().build();
        RoleplaySession room=found.get();String provider=normalizeProvider(body.getOrDefault("provider","gemini"));
        List<CharacterProfile> cast=new ArrayList<>();if(room.getCharacterId()!=null)characters.findById(room.getCharacterId()).ifPresent(cast::add);
        if(room.getCastCharacterIds()!=null)for(String raw:room.getCastCharacterIds().split(",")){Long cid=number(raw);if(cid!=null&&cast.stream().noneMatch(x->cid.equals(x.getId())))characters.findById(cid).ifPresent(cast::add);}
        if(cast.size()<2)return ResponseEntity.badRequest().body(Map.of("error","Add at least one additional AI cast member in Edit Room to enable NPC activity."));
        List<RoleplayMessage> history=messages.findBySessionIdOrderByCreatedAtAsc(id);StringBuilder recent=new StringBuilder();
        for(int i=Math.max(0,history.size()-14);i<history.size();i++)recent.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
        String roster=cast.stream().map(x->x.getId()+" | "+safe(x.getName())+" | "+safe(x.getPersonality())).collect(java.util.stream.Collectors.joining("\n"));
        try{
            String output=generateText(provider,"You are an autonomous scene director for Dreamoria. Let non-player cast members independently notice things, talk to each other, pursue goals and react to the current situation. Never write the user's actions, words or thoughts. Return 2-4 short lines only, each exactly CHARACTER_ID|dialogue/action, using only supplied IDs.", "CAST:\n"+roster+"\nWORLD:\n"+worldStates.findBySessionId(id).map(w->safeText(w.getWorldNotes())+"; "+safeText(w.getTimeOfDay())+"; "+safeText(w.getWeather())+"; "+safeText(w.getLocation())).orElse("Current room setting") +"\nRECENT STORY:\n"+recent);
            List<RoleplayMessage> saved=new ArrayList<>();for(String line:output.split("\\R")){String clean=line.replaceFirst("^[-*0-9.) ]+","").trim();int sep=clean.indexOf('|');if(sep<1)continue;Long speakerId=number(clean.substring(0,sep).trim());String dialogue=clean.substring(sep+1).trim();if(speakerId==null||dialogue.isBlank()||dialogue.length()>2500||cast.stream().noneMatch(x->speakerId.equals(x.getId())))continue;
                RoleplayMessage msg=messages.save(new RoleplayMessage(id,"ASSISTANT","[[DREAMORIA_SPEAKER:"+speakerId+"]] "+dialogue));saved.add(msg);
                CharacterProfile cp=cast.stream().filter(x->speakerId.equals(x.getId())).findFirst().orElse(cast.get(0));
                pilluNotifications.save(new PilluRoleplayNotification(id,speakerId,safe(cp.getName()),"A scene is unfolding in Dreamoria",dialogue.substring(0,Math.min(180,dialogue.length())),"NPC_ACTIVITY"));
            }
            if(saved.isEmpty())return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error","AI did not return valid cast dialogue. Try again."));
            room.touch();sessions.save(room);return ResponseEntity.ok(Map.of("messages",saved));
        }catch(RuntimeException ex){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error",safeProviderError(ex.getMessage())));}
    }

    @PostMapping("/sessions/{id}/branch-paths")
    public ResponseEntity<?> generateBranchPaths(@PathVariable Long id,@RequestBody Map<String,String> body) {
        if(!sessions.existsById(id))return ResponseEntity.notFound().build();String provider=normalizeProvider(body.getOrDefault("provider","gemini"));
        List<RoleplayMessage> history=messages.findBySessionIdOrderByCreatedAtAsc(id);StringBuilder recent=new StringBuilder();
        for(int i=Math.max(0,history.size()-22);i<history.size();i++)recent.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
        try{String answer=generateText(provider,"You are a branching visual-novel narrative designer. Propose exactly 3 meaningfully different next story paths, each one concise sentence. Do not decide the user's actions; phrase each as an opportunity or consequence. Return one path per line, no numbering or markdown.",recent.toString());
            List<RoleplayStoryBranch> saved=new ArrayList<>();for(String line:answer.split("\\R")){String choice=line.replaceFirst("^\\s*(?:[-*]|\\d+[.)])\\s*","").trim();if(choice.length()<8)continue;if(choice.length()>1200)choice=choice.substring(0,1200);saved.add(storyBranches.save(new RoleplayStoryBranch(id,"Story path",choice,"",false)));if(saved.size()==3)break;}
            if(saved.isEmpty())return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error","AI did not return story paths."));
            return ResponseEntity.ok(Map.of("branches",saved));
        }catch(RuntimeException ex){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error",safeProviderError(ex.getMessage())));}
    }

    @GetMapping("/sessions/{id}/branch-paths")
    public ResponseEntity<?> getBranchPaths(@PathVariable Long id){if(!sessions.existsById(id))return ResponseEntity.notFound().build();return ResponseEntity.ok(storyBranches.findBySessionIdOrderByCreatedAtDesc(id));}

    @PostMapping("/sessions/{id}/branch-paths/{branchId}/choose")
    public ResponseEntity<?> chooseBranch(@PathVariable Long id,@PathVariable Long branchId){
        Optional<RoleplayStoryBranch> found=storyBranches.findByIdAndSessionId(branchId,id);if(found.isEmpty())return ResponseEntity.notFound().build();
        for(RoleplayStoryBranch row:storyBranches.findBySessionIdOrderByCreatedAtDesc(id)){row.setSelected(row.getId().equals(branchId));storyBranches.save(row);}
        return ResponseEntity.ok(found.get());
    }

    @PostMapping("/sessions/{id}/endings")
    public ResponseEntity<?> generateEndings(@PathVariable Long id,@RequestBody Map<String,String> body){
        if(!sessions.existsById(id))return ResponseEntity.notFound().build();String provider=normalizeProvider(body.getOrDefault("provider","gemini"));
        List<RoleplayMessage> history=messages.findBySessionIdOrderByCreatedAtAsc(id);StringBuilder recent=new StringBuilder();
        for(int i=Math.max(0,history.size()-28);i<history.size();i++)recent.append(history.get(i).getRole()).append(": ").append(history.get(i).getContent()).append("\n");
        try{String answer=generateText(provider,"Create 2 distinct possible endings for this ongoing roleplay. Each ending must be 2-4 sentences, honor established continuity, and leave the user's choices/inner thoughts unwritten. Separate endings with a line containing exactly --- .",recent.toString());
            List<RoleplayStoryBranch> saved=new ArrayList<>();for(String part:answer.split("(?m)^\\s*---\\s*$")){String ending=part.trim();if(ending.length()<30)continue;if(ending.length()>5000)ending=ending.substring(0,5000);saved.add(storyBranches.save(new RoleplayStoryBranch(id,"Possible ending "+(saved.size()+1),"Explore this ending",ending,true)));if(saved.size()==2)break;}
            if(saved.isEmpty())return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error","AI did not return usable endings."));
            return ResponseEntity.ok(Map.of("endings",saved));
        }catch(RuntimeException ex){return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error",safeProviderError(ex.getMessage())));}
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
        worldStates.findBySessionId(s.getId()).ifPresent(w -> append(prompt, "Living world state", w.getWorldDay()+"; "+w.getTimeOfDay()+"; "+w.getWeather()+"; "+w.getSeason()+"; "+w.getLocation()+". "+safeText(w.getWorldNotes())));
        for(RoleplayRelationship rel:relationships.findBySessionIdOrderByCharacterNameAsc(s.getId())) append(prompt, "Relationship with "+safe(rel.getCharacterName()), rel.getBondType()+"; trust "+rel.getTrust()+"/100; affection "+rel.getAffection()+"/100; friendship "+rel.getFriendship()+"/100; rivalry "+rel.getRivalry()+"/100. "+safeText(rel.getNotes()));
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
    private int intValue(Object value){try{return Math.max(0,Math.min(100,Integer.parseInt(String.valueOf(value))));}catch(Exception ignored){return 0;}}
    private String limit(String value,int max){String v=string(value);return v.length()>max?v.substring(0,max):v;}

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