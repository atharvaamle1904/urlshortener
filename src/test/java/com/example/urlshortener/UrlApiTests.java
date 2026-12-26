package com.example.urlshortener;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.springframework.data.redis.core.StringRedisTemplate;
import static org.awaitility.Awaitility.await;
import java.time.Duration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UrlApiTests {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired StringRedisTemplate redis;

    @Test
    void redirectFillsCache() throws Exception {
        create("""
            {"longUrl":"https://spring.io","customAlias":"cache-me"}""")
                .andExpect(status().isCreated());

        mvc.perform(get("/cache-me")).andExpect(status().isFound());

        assertEquals("https://spring.io", redis.opsForValue().get("url:cache-me"));
    }

    @Test
    void newAliasClearsNotFoundEntry() throws Exception {
        mvc.perform(get("/late-alias")).andExpect(status().isNotFound());

        create("""
            {"longUrl":"https://spring.io","customAlias":"late-alias"}""")
                .andExpect(status().isCreated());

        mvc.perform(get("/late-alias")).andExpect(status().isFound());
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post("/api/v1/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void aliasRedirectsAndCannotBeReused() throws Exception {
        String body = """
                {"longUrl":"https://spring.io","customAlias":"spring-home"}""";

        create(body).andExpect(status().isCreated());
        mvc.perform(get("/spring-home"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://spring.io"));
        create(body).andExpect(status().isConflict());
    }

    @Test
    void rejectsBadInput() throws Exception {
        create("""
                {"longUrl":"ftp://example.com"}""")
                .andExpect(status().isBadRequest());
        create("""
                {"longUrl":"https://spring.io","customAlias":"admin"}""")
                .andExpect(status().isBadRequest());
        create("""
                {"longUrl":"https://spring.io","expiresAt":"2020-01-01T00:00:00Z"}""")
                .andExpect(status().isBadRequest());
    }

    @Test
    void expiredLinkIsGone() throws Exception {
        jdbc.sql("""
                INSERT INTO url_mapping (short_code, long_url, expires_at)
                VALUES ('old-link', 'https://spring.io', now() - interval '1 day')
                """).update();

        mvc.perform(get("/old-link")).andExpect(status().isGone());
    }

    @Test
    void unknownCodeIsNotFound() throws Exception {
        mvc.perform(get("/nothing1")).andExpect(status().isNotFound());
    }

    @Test
    void redirectIsCounted() throws Exception {
        create("""
            {"longUrl":"https://spring.io","customAlias":"track-me"}""")
                .andExpect(status().isCreated());

        mvc.perform(get("/track-me")).andExpect(status().isFound());
        mvc.perform(get("/track-me")).andExpect(status().isFound());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(get("/api/v1/urls/track-me/stats"))
                        .andExpect(jsonPath("$.totalClicks").value(2)));
    }
}