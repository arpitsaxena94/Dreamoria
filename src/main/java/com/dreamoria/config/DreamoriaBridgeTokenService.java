package com.dreamoria.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

@Component
public class DreamoriaBridgeTokenService {
    @Value("${DREAMORIA_OWNER_USERNAME:}") private String ownerUsername;
    @Value("${DREAMORIA_OWNER_PASSWORD:}") private String ownerPassword;

    public String issue(String username) {
        long expires = Instant.now().plusSeconds(1800).getEpochSecond();
        String payload = username + "|" + expires;
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + sign(encoded);
    }

    public boolean isValid(String token) {
        try {
            if (token == null || token.isBlank() || ownerPassword.isBlank() || ownerUsername.isBlank()) return false;
            String[] parts = token.split("\\.", 2);
            if (parts.length != 2) return false;
            if (!MessageDigest.isEqual(sign(parts[0]).getBytes(StandardCharsets.US_ASCII), parts[1].getBytes(StandardCharsets.US_ASCII))) return false;
            String[] fields = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split("\\|", 2);
            return fields.length == 2
                && MessageDigest.isEqual(fields[0].getBytes(StandardCharsets.UTF_8), ownerUsername.getBytes(StandardCharsets.UTF_8))
                && Long.parseLong(fields[1]) > Instant.now().getEpochSecond();
        } catch (Exception ignored) { return false; }
    }

    private String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(ownerPassword.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("Could not sign bridge token", e); }
    }
}
