package com.example.urlshortener.auth;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.urlshortener.common.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;

@Service
public class ApiKeyService {

    private final JdbcClient jdbc;
    private final SecureRandom random = new SecureRandom();
    private final RateLimiter limiter;
    private final HttpServletRequest request;

    public ApiKeyService(JdbcClient jdbc, RateLimiter limiter, HttpServletRequest request) {
        this.jdbc = jdbc;
        this.limiter = limiter;
        this.request = request;
    }

    private ResponseStatusException unauthorized() {
        limiter.check("bad-key", request.getRemoteAddr(), 20, Duration.ofMinutes(1));
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid API key");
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