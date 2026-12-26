package com.example.urlshortener.url;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class UrlCache {

    static final String NOT_FOUND = "!404";
    static final String GONE = "!410";

    private static final Logger log = LoggerFactory.getLogger(UrlCache.class);
    private static final String PREFIX = "url:";
    private static final Duration MAX_TTL = Duration.ofHours(24);

    private final StringRedisTemplate redis;

    public UrlCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public String get(String code) {
        try {
            return redis.opsForValue().get(PREFIX + code);
        } catch (DataAccessException e) {
            log.warn("Cache read failed: {}", e.getMessage());
            return null;
        }
    }

    public void putUrl(String code, String longUrl, Instant expiresAt) {
        Duration ttl = MAX_TTL;
        if (expiresAt != null) {
            Duration remaining = Duration.between(Instant.now(), expiresAt);
            if (remaining.compareTo(ttl) < 0) {
                ttl = remaining;
            }
        }
        put(code, longUrl, ttl);
    }

    public void putNotFound(String code) {
        put(code, NOT_FOUND, Duration.ofSeconds(30));
    }

    public void putGone(String code) {
        put(code, GONE, Duration.ofMinutes(5));
    }

    public void evict(String code) {
        try {
            redis.delete(PREFIX + code);
        } catch (DataAccessException e) {
            log.warn("Cache eviction failed: {}", e.getMessage());
        }
    }

    private void put(String code, String value, Duration ttl) {
        if (ttl.toMillis() <= 0) {
            return;
        }
        try {
            redis.opsForValue().setIfAbsent(PREFIX + code, value, ttl);
        } catch (DataAccessException e) {
            log.warn("Cache write failed: {}", e.getMessage());
        }
    }

    public void markDeleted(String code) {
        try {
            redis.opsForValue().set(PREFIX + code, GONE, Duration.ofMinutes(5));
        } catch (DataAccessException e) {
            log.warn("Cache update failed: {}", e.getMessage());
        }
    }

}