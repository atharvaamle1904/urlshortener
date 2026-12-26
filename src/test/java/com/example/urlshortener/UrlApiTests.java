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
import com.jayway.jsonpath.JsonPath;

@SpringBootTest(properties = {
        "app.rate-limit.create-anonymous=100",
        "app.rate-limit.keys=3"})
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

    private String newKey() throws Exception {
        String body = mvc.perform(post("/api/v1/keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name":"test"}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.apiKey");
    }

    @Test
    void redirectIsCounted() throws Exception {
        String key = newKey();
        create("""
            {"longUrl":"https://spring.io","customAlias":"track-me"}""", key)
                .andExpect(status().isCreated());

        mvc.perform(get("/track-me")).andExpect(status().isFound());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(get("/api/v1/urls/track-me/stats").header("X-API-Key", key))
                        .andExpect(jsonPath("$.totalClicks").value(1)));
    }

    @Test
    void onlyOwnerCanDelete() throws Exception {
        String key = newKey();
        create("""
            {"longUrl":"https://spring.io","customAlias":"delete-me"}""", key)
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/v1/urls/delete-me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/urls/delete-me").header("X-API-Key", key))
                .andExpect(status().isNoContent());
        mvc.perform(get("/delete-me")).andExpect(status().isGone());
    }

    @Test
    void keyGenerationIsRateLimited() throws Exception {
        for (int i = 0; i < 4; i++) {
            var result = mvc.perform(post("/api/v1/keys")
                    .with(r -> { r.setRemoteAddr("10.0.0.99"); return r; })
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"name":"limit"}"""));
            result.andExpect(i < 3 ? status().isCreated() : status().isTooManyRequests());
        }
    }

    private ResultActions create(String json, String key) throws Exception {
        return mvc.perform(post("/api/v1/urls")
                .header("X-API-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }


}