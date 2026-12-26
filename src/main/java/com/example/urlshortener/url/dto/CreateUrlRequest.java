package com.example.urlshortener.url.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public record CreateUrlRequest(
        @NotBlank @Size(max = 2048) String longUrl,
        @Pattern(regexp = "^[A-Za-z0-9_-]{3,32}$") String customAlias,
        @Future Instant expiresAt) {
}