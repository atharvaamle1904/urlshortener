package com.example.urlshortener.analytics;

import com.example.urlshortener.url.UrlMappingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class StatsController {

    private final ClickRepository clicks;
    private final UrlMappingRepository urls;

    public StatsController(ClickRepository clicks, UrlMappingRepository urls) {
        this.clicks = clicks;
        this.urls = urls;
    }

    @GetMapping("/api/v1/urls/{code}/stats")
    public StatsResponse stats(@PathVariable String code) {
        if (urls.findByShortCode(code).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Short link not found");
        }
        return clicks.stats(code);
    }
}