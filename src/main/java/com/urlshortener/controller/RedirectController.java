package com.urlshortener.controller;

import com.urlshortener.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import javax.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
public class RedirectController {
    
    @Autowired
    private UrlService urlService;
    
    @GetMapping("/r/{shortCode}")
    @Operation(summary = "Redirect to original URL", description = "Public endpoint that redirects to the original URL")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "302", description = "Redirect to original URL"),
        @ApiResponse(responseCode = "404", description = "URL not found"),
        @ApiResponse(responseCode = "410", description = "URL expired"),
        @ApiResponse(responseCode = "429", description = "Rate limit exceeded")
    })
    public ResponseEntity<Void> redirectToOriginalUrl(
            @Parameter(description = "Short code or custom alias") @PathVariable String shortCode,
            HttpServletRequest request) {
        
        try {
            String originalUrl = urlService.getOriginalUrl(shortCode);
            urlService.incrementClickCount(shortCode, request);
            
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(originalUrl))
                    .build();
        } catch (Exception e) {
            throw e;
        }
    }
}
