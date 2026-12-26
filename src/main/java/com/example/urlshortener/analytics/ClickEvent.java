package com.example.urlshortener.analytics;

import java.time.Instant;

public record ClickEvent(String shortCode, Instant clickedAt,
                         String referrer, String userAgent) {
}