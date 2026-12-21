package com.dreamoria.controller;

import com.dreamoria.config.DreamoriaBridgeTokenService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = {"https://pillu-ai.onrender.com", "https://localhost", "capacitor://localhost", "http://localhost:5173", "http://localhost:4173"}, allowCredentials = "true")
public class AuthController {
    @Value("${DREAMORIA_OWNER_USERNAME:}")
    private String ownerUsername;

    @Value("${DREAMORIA_OWNER_PASSWORD:}")
    private String ownerPassword;

    private final DreamoriaBridgeTokenService bridgeTokens;

    public AuthController(DreamoriaBridgeTokenService bridgeTokens) { this.bridgeTokens = bridgeTokens; }

    public record LoginRequest(String username, String password) {}

    @GetMapping("/status")
    public Map<String, Object> status(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        boolean authenticated = session != null && Boolean.TRUE.equals(session.getAttribute("dreamoriaOwner"));
        return Map.of("authenticated", authenticated,
                "username", authenticated ? String.valueOf(session.getAttribute("dreamoriaUsername")) : "");
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest body, HttpServletRequest request) {
        if (ownerUsername.isBlank() || ownerPassword.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Owner login is not configured. Set DREAMORIA_OWNER_USERNAME and DREAMORIA_OWNER_PASSWORD."));
        }
        String username = body == null || body.username() == null ? "" : body.username().trim();
        String password = body == null || body.password() == null ? "" : body.password();
        boolean userMatches = MessageDigest.isEqual(username.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                ownerUsername.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        boolean passwordMatches = MessageDigest.isEqual(password.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                ownerPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (!userMatches || !passwordMatches) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Incorrect username or password."));
        }
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute("dreamoriaOwner", true);
        session.setAttribute("dreamoriaUsername", username);
        session.setMaxInactiveInterval(60 * 60 * 12);
        return ResponseEntity.ok(Map.of("authenticated", true, "username", username, "bridgeToken", bridgeTokens.issue(username)));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return ResponseEntity.ok(Map.of("authenticated", false));
    }
}
