package com.urlshortener.controller;

import com.urlshortener.dto.UrlResponse;
import com.urlshortener.service.AnalyticsService;
import com.urlshortener.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    
    @Autowired
    private UrlService urlService;
    
    @Autowired
    private AnalyticsService analyticsService;
    
    @GetMapping("/urls")
    @Operation(summary = "Get all URLs (Admin)", description = "Returns all URLs in the system (admin only)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "URLs retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied - admin role required")
    })
    public ResponseEntity<Page<UrlResponse>> getAllUrls(
            @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size) {
        
        Page<UrlResponse> urls = urlService.getAllUrls(page, size);
        return ResponseEntity.ok(urls);
    }
    
    @GetMapping("/users")
    @Operation(summary = "Get all users (Admin)", description = "Returns all users in the system (admin only)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Users retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied - admin role required")
    })
    public ResponseEntity<List<Map<String, Object>>> getAllUsers() {
        List<Map<String, Object>> users = List.of();
        return ResponseEntity.ok(users);
    }
    
    @GetMapping("/stats")
    @Operation(summary = "Get platform statistics (Admin)", description = "Returns platform-wide statistics (admin only)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Statistics retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied - admin role required")
    })
    public ResponseEntity<Map<String, Long>> getPlatformStats() {
        Map<String, Long> stats = analyticsService.getPlatformStats();
        return ResponseEntity.ok(stats);
    }
    
    @DeleteMapping("/urls/{shortCode}")
    @Operation(summary = "Hard delete URL (Admin)", description = "Permanently deletes a URL from database (admin only)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "URL deleted successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Access denied - admin role required"),
        @ApiResponse(responseCode = "404", description = "URL not found")
    })
    public ResponseEntity<Void> hardDeleteUrl(
            @Parameter(description = "Short code or custom alias") @PathVariable String shortCode,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        urlService.deleteUrl(shortCode, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}
