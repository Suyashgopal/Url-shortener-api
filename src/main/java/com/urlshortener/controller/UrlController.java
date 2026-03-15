package com.urlshortener.controller;

import com.urlshortener.dto.ShortenRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/urls")
@SecurityRequirement(name = "bearerAuth")
public class UrlController {
    
    @Autowired
    private UrlService urlService;
    
    @PostMapping("/shorten")
    @Operation(summary = "Create a short URL", description = "Creates a short URL from a long URL")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Short URL created successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid input"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "409", description = "Custom alias already taken")
    })
    public ResponseEntity<UrlResponse> shortenUrl(
            @Valid @RequestBody ShortenRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        UrlResponse response = urlService.shortenUrl(request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
    
    @GetMapping
    @Operation(summary = "Get user URLs", description = "Returns all URLs created by the authenticated user")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "URLs retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<Page<UrlResponse>> getUserUrls(
            @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Filter by active status") @RequestParam(required = false) Boolean active,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        Page<UrlResponse> urls = urlService.getUserUrls(userDetails.getUsername(), page, size, active);
        return ResponseEntity.ok(urls);
    }
    
    @GetMapping("/{shortCode}")
    @Operation(summary = "Get URL details", description = "Returns detailed information about a specific URL")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "URL details retrieved"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "URL not found")
    })
    public ResponseEntity<UrlResponse> getUrlByShortCode(
            @Parameter(description = "Short code or custom alias") @PathVariable String shortCode,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        UrlResponse response = urlService.getUrlByShortCode(shortCode, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
    
    @DeleteMapping("/{shortCode}")
    @Operation(summary = "Delete URL", description = "Permanently deletes a URL (owner or admin only)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "URL deleted successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "URL not found")
    })
    public ResponseEntity<Void> deleteUrl(
            @Parameter(description = "Short code or custom alias") @PathVariable String shortCode,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        urlService.deleteUrl(shortCode, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
    
    @PatchMapping("/{shortCode}/deactivate")
    @Operation(summary = "Deactivate URL", description = "Deactivates a URL (owner or admin only)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "URL deactivated successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "URL not found")
    })
    public ResponseEntity<Map<String, String>> deactivateUrl(
            @Parameter(description = "Short code or custom alias") @PathVariable String shortCode,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        urlService.deactivateUrl(shortCode, userDetails.getUsername());
        Map<String, String> response = Map.of("message", "URL deactivated successfully");
        return ResponseEntity.ok(response);
    }
}
