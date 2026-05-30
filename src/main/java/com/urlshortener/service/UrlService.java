package com.urlshortener.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class UrlService {

    private static final String BASE62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_GENERATION_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ConcurrentMap<String, String> urlStore = new ConcurrentHashMap<>();
    private final String baseUrl;

    public UrlService(@Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.baseUrl = trimTrailingSlash(baseUrl);
    }

    public String shortenUrl(String originalUrl) {
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("URL cannot be null or empty");
        }

        String normalizedUrl = originalUrl.trim();
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String candidate = generateShortCode();
            if (urlStore.putIfAbsent(candidate, normalizedUrl) == null) {
                return baseUrl + "/r/" + candidate;
            }
        }

        throw new IllegalStateException("Could not generate a unique short code. Please try again.");
    }

    public String getOriginalUrl(String shortCode) {
        return urlStore.get(shortCode);
    }

    private String generateShortCode() {
        StringBuilder shortCode = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            shortCode.append(BASE62.charAt(RANDOM.nextInt(BASE62.length())));
        }
        return shortCode.toString();
    }

    private String trimTrailingSlash(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "http://localhost:8080";
        }

        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
