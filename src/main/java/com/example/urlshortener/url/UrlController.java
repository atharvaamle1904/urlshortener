package com.example.urlshortener.url;

import com.example.urlshortener.url.dto.CreateUrlRequest;
import com.example.urlshortener.url.dto.UrlResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.urlshortener.analytics.ClickEvent;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;

@RestController
public class UrlController {

    private final UrlService service;
    private final ApplicationEventPublisher events;

    public UrlController(UrlService service, ApplicationEventPublisher events) {
        this.service = service;
        this.events = events;
    }

    @PostMapping("/api/v1/urls")
    public ResponseEntity<UrlResponse> create(@Valid @RequestBody CreateUrlRequest request) {
        UrlResponse response = service.create(request);
        return ResponseEntity.created(URI.create(response.shortUrl())).body(response);
    }

    @GetMapping("/{code:[A-Za-z0-9_-]{3,32}}")
    public ResponseEntity<Void> redirect(
            @PathVariable String code,
            @RequestHeader(value = "Referer", required = false) String referrer,
            @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        String longUrl = service.resolve(code);
        events.publishEvent(new ClickEvent(code, Instant.now(), referrer, userAgent));
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(longUrl))
                .build();
    }
}