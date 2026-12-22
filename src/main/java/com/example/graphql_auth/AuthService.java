package com.example.graphql_auth;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    // Demo users: username -> SHA-256 hashed password
    private final Map<String, String> users = Map.of(
            "admin", hashPassword("admin123"),
            "user", hashPassword("user123"));

    // Active sessions: token -> username
    private final Map<String, String> activeTokens = new ConcurrentHashMap<>();

    // Validates credentials and returns a token if valid, otherwise null
    public String login(String username, String password) {
        if (username == null || password == null) {
            return null;
        }
        String storedHash = users.get(username);
        if (storedHash == null) {
            return null;
        }
        String providedHash = hashPassword(password);
        boolean matches = MessageDigest.isEqual(
                storedHash.getBytes(StandardCharsets.UTF_8),
                providedHash.getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            return null;
        }

        String token = UUID.randomUUID().toString();
        activeTokens.put(token, username);
        return token;
    }

    // Returns the username for a valid token, otherwise null
    public String getUsernameFromToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return activeTokens.get(token);
    }

    // Simple SHA-256 helper using built-in Java classes
    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}