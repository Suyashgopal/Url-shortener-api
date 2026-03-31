package com.urlshortener.service;

import com.urlshortener.model.UrlEntry;
import com.urlshortener.store.UrlStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.MalformedURLException;
import java.net.URL;
import java.security.SecureRandom;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
public class UrlService {

    private static final String BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_RETRIES = 10;
    private static final int MAX_URL_LENGTH = 2048;

    private final UrlStore urlStore;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Autowired(required = false)
    private ClickTrackingService clickTrackingService;

    public UrlService(UrlStore urlStore) {
        this.urlStore = urlStore;
    }

    public UrlEntry shorten(String originalUrl, String alias) {
        if (originalUrl == null || originalUrl.length() > MAX_URL_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "URL must not be null or exceed " + MAX_URL_LENGTH + " characters");
        }
        validateUrl(originalUrl);

        if (alias != null && !alias.isBlank()) {
            if (!alias.matches("[a-zA-Z0-9]{4,10}")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Alias must be 4-10 alphanumeric characters");
            }
            if (urlStore.exists(alias)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Alias already taken");
            }
            UrlEntry entry = new UrlEntry(alias, originalUrl);
            urlStore.save(entry);
            return entry;
        }

        for (int i = 0; i < MAX_RETRIES; i++) {
            String code = generateCode();
            if (!urlStore.exists(code)) {
                UrlEntry entry = new UrlEntry(code, originalUrl);
                urlStore.save(entry);
                return entry;
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Could not generate a unique short code after " + MAX_RETRIES + " attempts");
    }

    public String resolve(String shortCode, String ip) {
        // Check Redis cache first
        if (redisEnabled && redisTemplate != null) {
            String cached = redisTemplate.opsForValue().get("url:" + shortCode);
            if (cached != null) {
                trackClick(shortCode, ip);
                return cached;
            }
        }

        UrlEntry entry = urlStore.findByShortCode(shortCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Short code not found"));

        // Populate cache
        if (redisEnabled && redisTemplate != null) {
            redisTemplate.opsForValue().set("url:" + shortCode, entry.getOriginalUrl(), 1, TimeUnit.HOURS);
        }

        trackClick(shortCode, ip);
        return entry.getOriginalUrl();
    }

    public long countStoredUrls() {
        return urlStore.count();
    }

    public String buildShortUrl(String shortCode) {
        return baseUrl + "/" + shortCode;
    }

    private void trackClick(String shortCode, String ip) {
        if (clickTrackingService != null) {
            clickTrackingService.track(shortCode, ip);
        }
    }

    private String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(BASE62.charAt(random.nextInt(BASE62.length())));
        }
        return sb.toString();
    }

    private void validateUrl(String url) {
        try {
            URL parsed = new URL(url);
            String protocol = parsed.getProtocol();
            if (!"http".equals(protocol) && !"https".equals(protocol)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Only http and https protocols are allowed");
            }
        } catch (MalformedURLException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid URL: " + e.getMessage());
        }
    }
}
