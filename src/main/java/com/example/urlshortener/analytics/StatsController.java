package com.example.urlshortener.analytics;

import com.example.urlshortener.auth.ApiKeyService;
import com.example.urlshortener.url.UrlMappingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class StatsController {

    private final ClickRepository clicks;
    private final UrlMappingRepository urls;
    private final ApiKeyService keys;

    public StatsController(ClickRepository clicks, UrlMappingRepository urls, ApiKeyService keys) {
        this.clicks = clicks;
        this.urls = urls;
        this.keys = keys;
    }

    @GetMapping("/api/v1/urls/{code}/stats")
    public StatsResponse stats(
            @PathVariable String code,
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {
        long ownerId = keys.requireOwner(apiKey);
        if (!urls.existsByShortCodeAndOwnerId(code, ownerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Short link not found");
        }
        return clicks.stats(code);
    }

}