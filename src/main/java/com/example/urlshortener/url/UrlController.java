package com.example.urlshortener.url;

import com.example.urlshortener.analytics.ClickEvent;
import com.example.urlshortener.auth.ApiKeyService;
import com.example.urlshortener.common.RateLimiter;
import com.example.urlshortener.url.dto.CreateUrlRequest;
import com.example.urlshortener.url.dto.UrlResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;

@RestController
public class UrlController {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final UrlService service;
    private final ApiKeyService keys;
    private final RateLimiter limiter;
    private final ApplicationEventPublisher events;

    @Value("${app.rate-limit.create-anonymous:10}")
    private int anonymousLimit;

    @Value("${app.rate-limit.create-keyed:100}")
    private int keyedLimit;

    @Value("${app.rate-limit.redirect:300}")
    private int redirectLimit;

    public UrlController(UrlService service, ApiKeyService keys,
                         RateLimiter limiter, ApplicationEventPublisher events) {
        this.service = service;
        this.keys = keys;
        this.limiter = limiter;
        this.events = events;
    }

    @PostMapping("/api/v1/urls")
    public ResponseEntity<UrlResponse> create(
            @Valid @RequestBody CreateUrlRequest body,
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            HttpServletRequest request) {
        Long ownerId = keys.optionalOwner(apiKey);
        if (ownerId == null) {
            limiter.check("create-ip", request.getRemoteAddr(), anonymousLimit, MINUTE);
        } else {
            limiter.check("create-key", ownerId.toString(), keyedLimit, MINUTE);
        }
        UrlResponse response = service.create(body, ownerId);
        return ResponseEntity.created(URI.create(response.shortUrl())).body(response);
    }

    @DeleteMapping("/api/v1/urls/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code,
                       @RequestHeader(value = "X-API-Key", required = false) String apiKey) {
        service.delete(code, keys.requireOwner(apiKey));
    }

    @GetMapping("/{code:[A-Za-z0-9_-]{3,32}}")
    public ResponseEntity<Void> redirect(
            @PathVariable String code,
            @RequestHeader(value = "Referer", required = false) String referrer,
            @RequestHeader(value = "User-Agent", required = false) String userAgent,
            HttpServletRequest request) {
        limiter.check("redirect", request.getRemoteAddr(), redirectLimit, MINUTE);
        String longUrl = service.resolve(code);
        events.publishEvent(new ClickEvent(code, Instant.now(), referrer, userAgent));
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(longUrl)).build();
    }
}