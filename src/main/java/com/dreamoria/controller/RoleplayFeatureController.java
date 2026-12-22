package com.dreamoria.controller;

import com.dreamoria.model.*;
import com.dreamoria.repo.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import java.util.*;

/**
 * Additive roleplay feature API. It stores feature state separately from the
 * existing session/message tables so current conversations are never rewritten.
 */
@RestController
@RequestMapping("/api/roleplay/sessions/{id}/features")
@CrossOrigin(origins = "*")
public class RoleplayFeatureController {
    private final RoleplayFeatureStateRepository states;
    private final RoleplaySessionRepository sessions;
    private final CharacterRepository characters;
    private final RoleplayMessageRepository messages;
    private final ObjectMapper mapper;
    private final String geminiKey;
    private final String geminiModel;
    private final RestClient ai;
    private final String pilluWebhook;

    public RoleplayFeatureController(RoleplayFeatureStateRepository states,
            RoleplaySessionRepository sessions, CharacterRepository characters,
            RoleplayMessageRepository messages, ObjectMapper mapper,
            @Value("${dreamoria.ai.gemini.api-key:}") String geminiKey,
            @Value("${dreamoria.ai.gemini.model:gemini-2.5-flash}") String geminiModel,
            @Value("${dreamoria.ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/openai}") String baseUrl,
            @Value("${dreamoria.pillu.webhook-url:}") String pilluWebhook) {
        this.states = states; this.sessions = sessions; this.characters = characters;
        this.messages = messages; this.mapper = mapper;
        this.geminiKey = geminiKey == null ? "" : geminiKey.trim();
        this.geminiModel = geminiModel;
        String base = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.ai = RestClient.builder().baseUrl(base).build();
        this.pilluWebhook = pilluWebhook == null ? "" : pilluWebhook.trim();
    }

    @GetMapping
    public ResponseEntity<?> get(@PathVariable Long id) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        try {
            Map<String,Object> state = states.findBySessionId(id)
                .map(x -> read(x.getStateJson())).orElseGet(this::defaults);
            return ResponseEntity.ok(state);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Could not read roleplay feature state."));
        }
    }

    @PutMapping
    public ResponseEntity<?> save(@PathVariable Long id, @RequestBody Map<String,Object> body) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        try {
            Map<String,Object> merged = defaults();
            states.findBySessionId(id).ifPresent(x -> merged.putAll(read(x.getStateJson())));
            for (String key : List.of("relationships","npcSystem","world","branches","voice","notifications","storyStudio","timeline","travel","cast","music"))
                if (body.containsKey(key)) merged.put(key, body.get(key));
            String json = mapper.writeValueAsString(merged);
            RoleplayFeatureState row = states.findBySessionId(id).orElseGet(() -> new RoleplayFeatureState(id, "{}"));
            row.setStateJson(json);
            states.save(row);
            return ResponseEntity.ok(merged);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Feature settings could not be saved."));
        }
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@PathVariable Long id, @RequestBody Map<String,Object> body) {
        Optional<RoleplaySession> sessionOpt = sessions.findById(id);
        if (sessionOpt.isEmpty()) return ResponseEntity.notFound().build();
        if (geminiKey.isBlank()) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "Gemini API key is not configured for Dreamoria."));
        String feature = String.valueOf(body.getOrDefault("feature", "world"));
        Set<String> allowed = Set.of("relationships","npcSystem","world","branches","plot","twist","scene","travel","character","npcConversation","replay","entry","groupChat","dynamic");
        if (!allowed.contains(feature)) return ResponseEntity.badRequest().body(Map.of("error","Unsupported AI feature."));
        RoleplaySession session = sessionOpt.get();
        CharacterProfile character = characters.findById(session.getCharacterId()).orElse(null);
        List<RoleplayMessage> history = messages.findBySessionIdOrderByCreatedAtAsc(id);
        StringBuilder context = new StringBuilder();
        int from = Math.max(0, history.size()-24);
        for (int i=from;i<history.size();i++) {
            RoleplayMessage m=history.get(i);
            String line=String.valueOf(m.getContent());
            if(line.length()>1200) line=line.substring(0,1200)+"…";
            context.append(m.getRole()).append(": ").append(line).append("\n");
        }
        Map<String,Object> savedState=states.findBySessionId(id).map(x->read(x.getStateJson())).orElseGet(this::defaults);
        String relationshipMemory=String.valueOf(savedState.getOrDefault("relationships",Map.of()));
        String branchMemory=String.valueOf(savedState.getOrDefault("branches",Map.of()));
        String studioMemory=String.valueOf(savedState.getOrDefault("storyStudio",Map.of()));
        String worldMemory=String.valueOf(savedState.getOrDefault("world",Map.of()));
        String npcMemory=String.valueOf(savedState.getOrDefault("npcSystem",Map.of()));
        String travelMemory=String.valueOf(savedState.getOrDefault("travel",Map.of()));
        String characterInfo = character == null ? "" : "Character: "+character.getName()+"\nPersonality: "+character.getPersonality()+"\nBackstory: "+character.getBackstory()+"\nCharacter-wide memory shared across rooms: "+character.getCharacterMemory()+"\nCharacter goals, secret and voice profile: "+savedState.getOrDefault("cast",Map.of())+"\nCharacter expression direction: "+((Map<?,?>)savedState.getOrDefault("cast",Map.of())).getOrDefault("expression","neutral");
        String userDirection = String.valueOf(body.getOrDefault("prompt", ""));
        String instructions = switch(feature) {
            case "relationships" -> "Update persistent relationship memory using ONLY events supported by the conversation. Return exactly: TRUST: <0-100 integer>; AFFECTION: <0-100 integer>; MEMORY NOTES: <concise notes>. Consider saved baseline scores and change gradually, not dramatically, unless a major event justifies it. Track friendship, affection, jealousy, rivalry, trust, promises and unresolved conflicts. Clearly mark uncertain inferences.";
            case "npcSystem" -> "Act as a persistent anime-town simulation director. Create a living schedule for named NPCs: current activity, personal goal, next planned activity, likely meeting place, relationships and a believable trigger for approaching the player. Include at least 3 distinct NPC actions with time/location, dialogue hook and consequence. Respect school/work hours, shop opening times, weather, festival calendar and prior events. Do not make NPCs omniscient or control the player's character.";
            case "branches" -> "Create exactly three meaningfully different playable choices and three distinct possible endings. Use exact format: CHOICES: then numbered choice lines; ENDINGS: then numbered ending title — short description lines. Choices must lead to materially different consequences.";
            case "plot" -> "Write a continuity-aware next chapter with emotionally resonant character motivations, suspense, suitable romance/comedy/conflict, an earned twist and a strong cliffhanger. Let events emerge from past choices and relationship memory. Never decide the user's actions; end at a playable decision.";
            case "dynamic" -> "Generate one continuity-aware event of the requested type. Ground it in character motives and past events, include setup, believable reactions, consequences and a playable hook. Do not force romance or danger if it is not earned. Never decide the user's actions.";
            case "twist" -> "Create one surprising but earned plot twist with subtle foreshadowing, consequences and a playable scene hook.";
            case "scene" -> "Write a cinematic scene transition with sensory details, atmosphere, character entrances and a natural opening for the user.";
            case "travel" -> "Create a believable journey to the requested destination, updating world time/weather and ending with an arrival hook.";
            case "character" -> "Create a character profile card: visual design prompt, voice/personality, goals, secret, fear, relationship hooks and backstory. Mark invented details as proposals.";
            case "npcConversation" -> "Write a short autonomous conversation between present NPCs that reveals goals and creates an interaction opportunity. Never speak for the user's character.";
            case "entry" -> "Write a vivid, dramatic entrance for the named assigned character, with physical action, atmosphere, dialogue and a playable hook. Do not control the user's character.";
            case "groupChat" -> "Write a multi-character dialogue scene. Every line must use the exact format Character Name: dialogue. Keep each character's voice distinct, let characters respond to one another, and never speak for the user.";
            case "replay" -> "Create a chronological recap of recent scenes with locations, characters, emotional beats and unresolved hooks.";
            default -> "Simulate a persistent living anime town. Advance the in-world clock by a believable interval and describe the resulting time-of-day, weather, season, school timetable, shop activity, festival/calendar activity and independent NPC routines. Include 2-3 events that can happen without the player, with clear locations and optional hooks. Respect saved world rules and never override player decisions.";
        };
        try {
            Map<String,Object> request = new LinkedHashMap<>();
            request.put("model",geminiModel); request.put("temperature",0.8);
            request.put("messages",List.of(
                Map.of("role","system","content","You are Dreamoria's continuity-aware roleplay game master. Never control the user's character. Be specific, immersive and consistent. "+instructions),
                Map.of("role","user","content","Room: "+session.getTitle()+"\\nScene: "+session.getScene()+"\\nScenario: "+session.getScenario()+"\\nLong-term story memory: "+session.getStoryMemory()+"\\nSaved relationship memory and baseline scores: "+relationshipMemory+"\\nCurrent branch and prior choices/endings: "+branchMemory+"\\nStory Studio settings: "+studioMemory+"\\nPersistent world clock, weather, season, timetable, festivals and shops: "+worldMemory+"\\nNPC autonomy settings and routines: "+npcMemory+"\\nVisited/current travel locations: "+travelMemory+"\\n"+characterInfo+"\\nUser direction: "+userDirection+"\\nRecent conversation (chronological):\\n"+context)
            ));
            JsonNode response=ai.post().uri("chat/completions").headers(h->h.setBearerAuth(geminiKey))
                .contentType(MediaType.APPLICATION_JSON).body(request).retrieve().body(JsonNode.class);
            String output=response==null?"":response.path("choices").path(0).path("message").path("content").asText("").trim();
            if(output.isBlank()) throw new IllegalStateException("Empty AI response");
            return ResponseEntity.ok(Map.of("feature",feature,"content",output));
        } catch(Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error","AI generation failed. Check Gemini configuration and try again."));
        }
    }

    @GetMapping("/character-memory")
    public ResponseEntity<?> getCharacterMemory(@PathVariable Long id) {
        Optional<RoleplaySession> s=sessions.findById(id);
        if(s.isEmpty()) return ResponseEntity.notFound().build();
        return characters.findById(s.get().getCharacterId())
            .map(ch -> ResponseEntity.ok(Map.of("memory", ch.getCharacterMemory()==null?"":ch.getCharacterMemory())))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/character-memory")
    public ResponseEntity<?> saveCharacterMemory(@PathVariable Long id, @RequestBody Map<String,Object> body) {
        Optional<RoleplaySession> s=sessions.findById(id);
        if(s.isEmpty()) return ResponseEntity.notFound().build();
        return characters.findById(s.get().getCharacterId()).map(ch -> {
            ch.setCharacterMemory(String.valueOf(body.getOrDefault("memory","")));
            characters.save(ch);
            return ResponseEntity.ok(Map.of("saved",true,"memory",ch.getCharacterMemory()));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/notify")
    public ResponseEntity<?> notifyPillu(@PathVariable Long id, @RequestBody Map<String,Object> body) {
        if (!sessions.existsById(id)) return ResponseEntity.notFound().build();
        if (pilluWebhook.isBlank()) return ResponseEntity.ok(Map.of("saved",true,"pilluConnected",false,
            "message","Notification preferences can be saved here. Set DREAMORIA_PILLU_WEBHOOK_URL on Render to forward events to Pillu AI."));
        try {
            Map<String,Object> payload = new LinkedHashMap<>(body);
            payload.put("source","Dreamoria"); payload.put("sessionId",id);
            ai.post().uri(pilluWebhook).contentType(MediaType.APPLICATION_JSON).body(payload).retrieve().toBodilessEntity();
            return ResponseEntity.ok(Map.of("saved",true,"pilluConnected",true));
        } catch(Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("saved",true,"pilluConnected",false,
                "message","Preferences saved, but Pillu webhook delivery failed."));
        }
    }

    private Map<String,Object> defaults() {
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("relationships",Map.of("notes","","trust",50,"affection",50));
        m.put("npcSystem",Map.of("enabled",false,"rules",""));
        m.put("world",Map.of("time","Morning","weather","Clear","state",""));
        m.put("branches",Map.of("active","Main Story","choices","","endings",""));
        m.put("voice",Map.of("enabled",true,"emotion","neutral","rate",1.0));
        m.put("notifications",Map.of("enabled",false,"greetings",true,"reminders",true,"events",true));
        m.put("storyStudio",Map.of("genre","Anime Adventure","pacing","Balanced","stakes","Emotional","prompt",""));
        m.put("timeline",Map.of("events",List.of(),"savePoints",List.of()));
        m.put("travel",Map.of("location","Home","destination",""));
        m.put("cast",Map.of("voiceProfile","default","mood","neutral","goals","","secret","","visualPrompt",""));
        m.put("music",Map.of("url","","enabled",false));
        return m;
    }
    private Map<String,Object> read(String json) {
        try { return mapper.readValue(json,new TypeReference<Map<String,Object>>(){}); }
        catch(Exception e) { return defaults(); }
    }
}