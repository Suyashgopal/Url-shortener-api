package com.urlshortener.dto;

import java.time.Instant;

public class UrlResponse {
    
    private String shortCode;
    private String shortUrl;
    private String originalUrl;
    private Instant expiresAt;
    private Instant createdAt;
    private Long clickCount;
    private boolean active;
    private String customAlias;
    
    public UrlResponse() {}
    
    public UrlResponse(String shortCode, String shortUrl, String originalUrl, 
                      Instant expiresAt, Instant createdAt, Long clickCount, 
                      boolean active, String customAlias) {
        this.shortCode = shortCode;
        this.shortUrl = shortUrl;
        this.originalUrl = originalUrl;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.clickCount = clickCount;
        this.active = active;
        this.customAlias = customAlias;
    }
    
    public String getShortCode() {
        return shortCode;
    }
    
    public void setShortCode(String shortCode) {
        this.shortCode = shortCode;
    }
    
    public String getShortUrl() {
        return shortUrl;
    }
    
    public void setShortUrl(String shortUrl) {
        this.shortUrl = shortUrl;
    }
    
    public String getOriginalUrl() {
        return originalUrl;
    }
    
    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }
    
    public Instant getExpiresAt() {
        return expiresAt;
    }
    
    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
    
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
    
    public Long getClickCount() {
        return clickCount;
    }
    
    public void setClickCount(Long clickCount) {
        this.clickCount = clickCount;
    }
    
    public boolean isActive() {
        return active;
    }
    
    public void setActive(boolean active) {
        this.active = active;
    }
    
    public String getCustomAlias() {
        return customAlias;
    }
    
    public void setCustomAlias(String customAlias) {
        this.customAlias = customAlias;
    }
}
