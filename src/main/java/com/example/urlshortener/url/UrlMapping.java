package com.example.urlshortener.url;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "url_mapping")
@SuppressWarnings("unused")
public class UrlMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "short_code", nullable = false, unique = true)
    private String shortCode;

    @Column(name = "long_url", nullable = false)
    private String longUrl;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "owner_id")
    private Long ownerId;

    protected UrlMapping() {
    }

    public String getLongUrl() {
        return longUrl;
    }

    public boolean isAvailable() {
        return active && (expiresAt == null || expiresAt.isAfter(Instant.now()));
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}