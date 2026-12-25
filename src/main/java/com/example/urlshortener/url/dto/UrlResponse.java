package com.example.urlshortener.url.dto;

public record UrlResponse(String shortCode, String shortUrl, String longUrl) {
}