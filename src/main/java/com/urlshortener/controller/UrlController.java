package com.urlshortener.controller;

import com.urlshortener.model.UrlEntry;
import com.urlshortener.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@Tag(name = "URL Shortener", description = "Shorten and resolve URLs")
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/shorten")
    @Operation(summary = "Shorten a URL", description = "Accepts a URL and optional alias, returns a short URL")
    public ResponseEntity<Map<String, String>> shorten(@RequestBody Map<String, String> body) {
        String originalUrl = body.get("url");
        String alias = body.get("alias");

        UrlEntry entry = urlService.shorten(originalUrl, alias);
        String shortUrl = urlService.buildShortUrl(entry.getShortCode());

        return ResponseEntity.ok(Map.of(
                "shortUrl", shortUrl,
                "originalUrl", entry.getOriginalUrl(),
                "shortCode", entry.getShortCode()
        ));
    }

    @GetMapping("/{shortCode:[a-zA-Z0-9]{4,10}}")
    @Operation(summary = "Redirect to original URL")
    public ResponseEntity<Void> redirect(
            @PathVariable String shortCode,
            HttpServletRequest request) {

        String ip = getClientIp(request);
        String originalUrl = urlService.resolve(shortCode, ip);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.LOCATION, originalUrl);
        return ResponseEntity.status(HttpStatus.FOUND).headers(headers).build();
    }

    @GetMapping("/info")
    @Operation(summary = "Service info", description = "Returns service status and stored URL count")
    public ResponseEntity<Map<String, Object>> info() {
        return ResponseEntity.ok(Map.of(
                "status", "running",
                "storedUrls", urlService.countStoredUrls()
        ));
    }

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
