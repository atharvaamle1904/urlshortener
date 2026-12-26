package com.example.urlshortener.auth;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApiKeyService {

    private final JdbcClient jdbc;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public String create(String name) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String key = "us_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.sql("INSERT INTO api_key (name, key_hash) VALUES (:name, :hash)")
                .param("name", name)
                .param("hash", hash(key))
                .update();
        return key;
    }

    /** Null when no key is sent; 401 when the key is wrong. */
    public Long optionalOwner(String key) {
        return key == null ? null : requireOwner(key);
    }

    public long requireOwner(String key) {
        if (key == null) {
            throw unauthorized();
        }
        return jdbc.sql("SELECT id FROM api_key WHERE key_hash = :hash AND NOT revoked")
                .param("hash", hash(key))
                .query(Long.class)
                .optional()
                .orElseThrow(this::unauthorized);
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid API key");
    }

    private String hash(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}