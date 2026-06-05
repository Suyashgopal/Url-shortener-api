package com.urlshortener.controller;

import com.urlshortener.exception.DuplicateAliasException;
import com.urlshortener.service.ClickTrackingService;
import com.urlshortener.service.UrlService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
public class UrlController {
    
    private final UrlService urlService;
    private final ClickTrackingService clickTrackingService;
    
    @PostMapping("/shorten")
    public ResponseEntity<?> shortenUrl(@RequestBody Map<String, String> request, HttpServletRequest httpRequest) {
        try {
            String url = request.get("url");
            String alias = request.get("alias");
            
            // Validate URL field
            if (url == null || url.trim().isEmpty()) {
                Map<String, String> error = new HashMap<>();
                error.put("error", "URL is required");
                return ResponseEntity.badRequest().body(error);
            }
            
            String shortUrl = urlService.shortenUrl(url, alias);
            
            Map<String, String> response = new HashMap<>();
            response.put("shortUrl", shortUrl);
            response.put("originalUrl", url.trim());
            
            return ResponseEntity.ok(response);
            
        } catch (DuplicateAliasException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Alias already taken");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
        } catch (IllegalArgumentException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        } catch (IllegalStateException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);
        } catch (Exception e) {
            log.error("Unexpected error while shortening URL", e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Internal server error");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    @GetMapping("/{shortCode}")
    public ResponseEntity<?> redirectToOriginalUrl(@PathVariable String shortCode, HttpServletRequest request) {
        try {
            // Validate shortCode format
            if (!shortCode.matches("[a-zA-Z0-9]{4,20}")) {
                Map<String, String> error = new HashMap<>();
                error.put("error", "Invalid short code format");
                return ResponseEntity.badRequest().body(error);
            }
            
            String originalUrl = urlService.getOriginalUrl(shortCode);
            
            if (originalUrl == null) {
                Map<String, String> error = new HashMap<>();
                error.put("error", "Short URL not found");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
            }
            
            // Track click asynchronously (non-blocking)
            clickTrackingService.trackClick(shortCode, request.getRemoteAddr());
            
            // Increment click count asynchronously (non-blocking)
            urlService.incrementClickCount(shortCode);
            
            // Return redirect
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header("Location", originalUrl)
                    .build();
            
        } catch (Exception e) {
            log.error("Unexpected error while redirecting", e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Internal server error");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
    
    @GetMapping("/info")
    public ResponseEntity<?> getInfo() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "running");
        response.put("note", "In-memory storage resets on restart");
        return ResponseEntity.ok(response);
    }
}
