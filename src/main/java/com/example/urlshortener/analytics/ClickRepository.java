package com.example.urlshortener.analytics;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClickRepository {

    private final JdbcClient jdbc;

    public ClickRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void save(ClickEvent event) {
        jdbc.sql("""
                INSERT INTO click_event (short_code, clicked_at, referrer, user_agent)
                VALUES (:code, :at, :referrer, :agent)
                """)
                .param("code", event.shortCode())
                .param("at", event.clickedAt().atOffset(ZoneOffset.UTC))
                .param("referrer", trim(event.referrer()))
                .param("agent", trim(event.userAgent()))
                .update();
    }

    public StatsResponse stats(String code) {
        var daily = jdbc.sql("""
                SELECT (clicked_at AT TIME ZONE 'UTC')::date AS day, count(*) AS clicks
                FROM click_event
                WHERE short_code = :code AND clicked_at >= now() - interval '7 days'
                GROUP BY 1 ORDER BY 1
                """)
                .param("code", code)
                .query((rs, n) -> new StatsResponse.DailyClicks(
                        rs.getObject("day", LocalDate.class), rs.getLong("clicks")))
                .list();

        var referrers = jdbc.sql("""
                SELECT COALESCE(referrer, 'direct') AS source, count(*) AS clicks
                FROM click_event
                WHERE short_code = :code
                GROUP BY 1 ORDER BY 2 DESC LIMIT 5
                """)
                .param("code", code)
                .query((rs, n) -> new StatsResponse.Referrer(
                        rs.getString("source"), rs.getLong("clicks")))
                .list();

        return jdbc.sql("""
                SELECT count(*) AS total, max(clicked_at) AS last_clicked
                FROM click_event WHERE short_code = :code
                """)
                .param("code", code)
                .query((rs, n) -> {
                    var last = rs.getObject("last_clicked", OffsetDateTime.class);
                    return new StatsResponse(code, rs.getLong("total"),
                            last == null ? null : last.toInstant(), daily, referrers);
                })
                .single();
    }

    private String trim(String value) {
        return value == null || value.length() <= 500 ? value : value.substring(0, 500);
    }
}