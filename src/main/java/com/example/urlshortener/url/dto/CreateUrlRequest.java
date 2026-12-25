package com.example.urlshortener.url.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUrlRequest(@NotBlank @Size(max = 2048) String longUrl) {
}