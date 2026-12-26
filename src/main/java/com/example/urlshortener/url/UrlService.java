package com.example.urlshortener.url;

import com.example.urlshortener.common.ShortCodeGenerator;
import com.example.urlshortener.url.dto.UrlResponse;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.urlshortener.url.dto.CreateUrlRequest;
import java.time.Instant;
import java.util.Set;

@Service
public class UrlService {

    private static final int MAX_ATTEMPTS = 5;

    private final UrlMappingRepository repository;
    private final UrlInsertDao insertDao;
    private final ShortCodeGenerator generator;
    private final String baseUrl;
    private static final Set<String> RESERVED =
            Set.of("api", "actuator", "admin", "health", "assets");

    public UrlService(UrlMappingRepository repository, UrlInsertDao insertDao,
                      ShortCodeGenerator generator,
                      @Value("${app.base-url}") String baseUrl) {
        this.repository = repository;
        this.insertDao = insertDao;
        this.generator = generator;
        this.baseUrl = baseUrl;
    }

    public UrlResponse create(CreateUrlRequest request) {
        String longUrl = request.longUrl().trim();
        validate(longUrl);
        Instant expiresAt = request.expiresAt();
        String alias = request.customAlias();

        if (alias != null) {
            if (RESERVED.contains(alias.toLowerCase())) {
                throw badRequest("This alias is reserved");
            }
            if (!insertDao.insertIfAbsent(alias, longUrl, expiresAt)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Alias already taken");
            }
            return response(alias, longUrl, expiresAt);
        }

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String code = generator.generate();
            if (insertDao.insertIfAbsent(code, longUrl, expiresAt)) {
                return response(code, longUrl, expiresAt);
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Could not generate a unique code, please retry");
    }

    private UrlResponse response(String code, String longUrl, Instant expiresAt) {
        return new UrlResponse(code, baseUrl + "/" + code, longUrl, expiresAt);
    }

    public String resolve(String code) {
        UrlMapping mapping = repository.findByShortCode(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Short link not found"));
        if (!mapping.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.GONE, "Short link is no longer available");
        }
        return mapping.getLongUrl();
    }

    private void validate(String longUrl) {
        try {
            URI uri = new URI(longUrl);
            String scheme = uri.getScheme();
            boolean web = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (!web || uri.getHost() == null) {
                throw badRequest("Only valid http and https URLs are allowed");
            }
            if (uri.getHost().equalsIgnoreCase(URI.create(baseUrl).getHost())) {
                throw badRequest("Links to this shortener are not allowed");
            }
        } catch (URISyntaxException e) {
            throw badRequest("Malformed URL");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}