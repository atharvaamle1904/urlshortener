package com.example.urlshortener.auth;

import com.example.urlshortener.common.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class ApiKeyController {

    public record KeyRequest(@NotBlank @Size(max = 100) String name) {
    }

    public record KeyResponse(String name, String apiKey) {
    }

    private final ApiKeyService keys;
    private final RateLimiter limiter;
    private final int limit;

    public ApiKeyController(ApiKeyService keys, RateLimiter limiter,
                            @Value("${app.rate-limit.keys:5}") int limit) {
        this.keys = keys;
        this.limiter = limiter;
        this.limit = limit;
    }

    @PostMapping("/api/v1/keys")
    @ResponseStatus(HttpStatus.CREATED)
    public KeyResponse create(@Valid @RequestBody KeyRequest body, HttpServletRequest request) {
        limiter.check("keys", request.getRemoteAddr(), limit, Duration.ofHours(1));
        return new KeyResponse(body.name(), keys.create(body.name()));
    }
}