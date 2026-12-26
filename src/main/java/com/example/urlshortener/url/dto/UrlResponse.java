package com.example.urlshortener.url.dto;

import java.time.Instant;

public record UrlResponse(String shortCode, String shortUrl,
                          String longUrl, Instant expiresAt) {
}