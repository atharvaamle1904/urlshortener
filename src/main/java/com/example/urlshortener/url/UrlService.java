package com.example.urlshortener.url;

import com.example.urlshortener.common.ShortCodeGenerator;
import com.example.urlshortener.url.dto.CreateUrlRequest;
import com.example.urlshortener.url.dto.UrlResponse;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UrlService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Set<String> RESERVED =
            Set.of("api", "actuator", "admin", "health", "assets");
    private static final Pattern LOOPBACK = Pattern.compile(
            "localhost|127(\\.\\d{1,3}){3}|0\\.0\\.0\\.0|\\[::1\\]", Pattern.CASE_INSENSITIVE);

    private final UrlMappingRepository repository;
    private final UrlInsertDao insertDao;
    private final UrlCache cache;
    private final ShortCodeGenerator generator;
    private final String baseUrl;

    public UrlService(UrlMappingRepository repository,
                      UrlInsertDao insertDao,
                      UrlCache cache,
                      ShortCodeGenerator generator,
                      @Value("${app.base-url}") String baseUrl) {
        this.repository = repository;
        this.insertDao = insertDao;
        this.cache = cache;
        this.generator = generator;
        this.baseUrl = baseUrl;
    }

    public UrlResponse create(CreateUrlRequest request, Long ownerId) {
        String longUrl = request.longUrl().trim();
        validate(longUrl);
        Instant expiresAt = request.expiresAt();
        String alias = request.customAlias();

        if (alias != null) {
            if (RESERVED.contains(alias.toLowerCase())) {
                throw badRequest("This alias is reserved");
            }
            if (!insertDao.insertIfAbsent(alias, longUrl, expiresAt, ownerId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Alias already taken");
            }
            return response(alias, longUrl, expiresAt);
        }

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String code = generator.generate();
            if (insertDao.insertIfAbsent(code, longUrl, expiresAt, ownerId)) {
                return response(code, longUrl, expiresAt);
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Could not generate a unique code, please retry");
    }

    public String resolve(String code) {
        String cached = cache.get(code);
        if (UrlCache.NOT_FOUND.equals(cached)) {
            throw notFound();
        }
        if (UrlCache.GONE.equals(cached)) {
            throw gone();
        }
        if (cached != null) {
            return cached;
        }

        UrlMapping mapping = repository.findByShortCode(code).orElse(null);
        if (mapping == null) {
            cache.putNotFound(code);
            throw notFound();
        }
        if (!mapping.isAvailable()) {
            cache.putGone(code);
            throw gone();
        }
        cache.putUrl(code, mapping.getLongUrl(), mapping.getExpiresAt());
        return mapping.getLongUrl();
    }

    public void delete(String code, long ownerId) {
        if (repository.deactivate(code, ownerId) == 0) {
            throw notFound(); // same answer for missing and not yours
        }
        cache.markDeleted(code);
    }

    private UrlResponse response(String code, String longUrl, Instant expiresAt) {
        cache.evict(code); // clears an earlier "not found" entry for this alias
        return new UrlResponse(code, baseUrl + "/" + code, longUrl, expiresAt);
    }

    private void validate(String longUrl) {
        try {
            URI uri = new URI(longUrl);
            String scheme = uri.getScheme();
            boolean web = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            String host = uri.getHost();

            // 1. Must be a proper web address
            if (!web || host == null) {
                throw badRequest("Only valid http and https URLs are allowed");
            }

            // 2. Must not point to the local machine
            if (LOOPBACK.matcher(host).matches()) {
                throw badRequest("Links to local addresses are not allowed");
            }

            // 3. Must not point back to this shortener
            String ownHost = URI.create(baseUrl).getHost();
            if (host.equalsIgnoreCase(ownHost)) {
                throw badRequest("Links to this shortener are not allowed");
            }
        } catch (URISyntaxException e) {
            throw badRequest("Malformed URL");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Short link not found");
    }

    private ResponseStatusException gone() {
        return new ResponseStatusException(HttpStatus.GONE, "Short link is no longer available");
    }
}