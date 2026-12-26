package com.example.urlshortener.url;

import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UrlInsertDao {

    private final JdbcClient jdbc;

    public UrlInsertDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean insertIfAbsent(String code, String longUrl, Instant expiresAt) {
        return jdbc.sql("""
                        INSERT INTO url_mapping (short_code, long_url, expires_at)
                        VALUES (:code, :longUrl, :expiresAt)
                        ON CONFLICT (short_code) DO NOTHING
                        """)
                .param("code", code)
                .param("longUrl", longUrl)
                .param("expiresAt",
                        expiresAt == null ? null : expiresAt.atOffset(ZoneOffset.UTC),
                        Types.TIMESTAMP_WITH_TIMEZONE)
                .update() == 1;
    }
}