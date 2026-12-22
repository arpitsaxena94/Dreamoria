package com.dreamoria.controller;

import com.dreamoria.model.CharacterProfile;
import com.dreamoria.model.RoleplaySession;
import com.dreamoria.repo.CharacterRepository;
import com.dreamoria.repo.RoleplaySessionRepository;
import com.dreamoria.repo.PilluRoleplayNotificationRepository;
import com.dreamoria.config.DreamoriaBridgeTokenService;
import com.dreamoria.model.PilluRoleplayNotification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Read-only bridge for the signed-in Dreamoria owner to choose a roleplay
 * character as the Pillu AI notification companion.
 */
@RestController
@RequestMapping("/api/pillu-bridge")
@CrossOrigin(origins = {"https://pillu-ai.onrender.com", "https://localhost", "capacitor://localhost", "http://localhost:5173", "http://localhost:4173"}, allowCredentials = "true")
public class PilluBridgeController {
    private final CharacterRepository characters;
    private final RoleplaySessionRepository sessions;
    private final PilluRoleplayNotificationRepository notifications;
    private final DreamoriaBridgeTokenService bridgeTokens;

    public PilluBridgeController(CharacterRepository characters, RoleplaySessionRepository sessions, PilluRoleplayNotificationRepository notifications, DreamoriaBridgeTokenService bridgeTokens) {
        this.characters = characters;
        this.sessions = sessions;
        this.notifications = notifications;
        this.bridgeTokens = bridgeTokens;
    }

    @GetMapping("/roleplay-characters")
    public List<Map<String, Object>> roleplayCharacters() {
        LinkedHashMap<Long, Map<String, Object>> result = new LinkedHashMap<>();
        for (RoleplaySession session : sessions.findAllByOrderByUpdatedAtDesc()) {
            LinkedHashSet<Long> ids = new LinkedHashSet<>();
            if (session.getCharacterId() != null) ids.add(session.getCharacterId());
            String cast = session.getCastCharacterIds();
            if (cast != null) for (String value : cast.split(",")) {
                try { ids.add(Long.parseLong(value.trim())); } catch (NumberFormatException ignored) {}
            }
            for (Long id : ids) {
                if (result.containsKey(id)) continue;
                CharacterProfile c = characters.findById(id).orElse(null);
                if (c == null) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("characterId", c.getId());
                item.put("name", safe(c.getName()));
                item.put("role", safe(c.getRole()));
                item.put("gender", safe(c.getGender()));
                item.put("image", safe(c.getImage()));
                item.put("bio", safe(c.getBio()));
                item.put("personality", safe(c.getPersonality()));
                item.put("traits", safe(c.getTraits()));
                item.put("quirks", safe(c.getQuirks()));
                item.put("backstory", safe(c.getBackstory()));
                item.put("sessionId", session.getId());
                item.put("sessionTitle", safe(session.getTitle()));
                item.put("sessionUpdatedAt", session.getUpdatedAt());
                result.put(id, item);
            }
        }
        return new ArrayList<>(result.values());
    }

    @GetMapping("/notifications/latest")
    public ResponseEntity<?> latestNotification(@RequestHeader(value="Authorization",required=false) String authorization) {
        String token=authorization!=null&&authorization.startsWith("Bearer ")?authorization.substring(7).trim():"";
        if(!bridgeTokens.isValid(token))return ResponseEntity.status(401).body(Map.of("error","Dreamoria bridge sign-in required."));
        long latest=notifications.findTop1ByOrderByIdDesc().map(PilluRoleplayNotification::getId).orElse(0L);
        return ResponseEntity.ok(Map.of("latestId",latest));
    }

    @GetMapping("/notifications")
    public ResponseEntity<?> notifications(@RequestHeader(value="Authorization",required=false) String authorization,
                                           @RequestParam(defaultValue="0") Long afterId) {
        String token=authorization!=null&&authorization.startsWith("Bearer ")?authorization.substring(7).trim():"";
        if(!bridgeTokens.isValid(token))return ResponseEntity.status(401).body(Map.of("error","Dreamoria bridge sign-in required."));
        List<Map<String,Object>> items=new ArrayList<>();
        for(PilluRoleplayNotification event:notifications.findTop30ByIdGreaterThanOrderByIdAsc(Math.max(0,afterId))){
            Map<String,Object> item=new LinkedHashMap<>();item.put("id",event.getId());item.put("sessionId",event.getSessionId());
            item.put("characterId",event.getCharacterId());item.put("characterName",safe(event.getCharacterName()));
            item.put("title",safe(event.getTitle()));item.put("body",safe(event.getBody()));item.put("eventType",safe(event.getEventType()));
            item.put("createdAt",event.getCreatedAt());items.add(item);
        }
        return ResponseEntity.ok(items);
    }

    private String safe(String value) { return value == null ? "" : value; }
}
