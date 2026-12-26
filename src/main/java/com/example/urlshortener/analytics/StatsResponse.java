package com.example.urlshortener.analytics;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record StatsResponse(String shortCode, long totalClicks, Instant lastClickedAt,
                            List<DailyClicks> daily, List<Referrer> topReferrers) {

    public record DailyClicks(LocalDate day, long clicks) {
    }

    public record Referrer(String referrer, long clicks) {
    }
}