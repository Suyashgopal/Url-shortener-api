package com.urlshortener.dto;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public class ShortenRequest {
    
    @NotBlank(message = "Original URL is required")
    @Pattern(regexp = "^(https?|ftp):\\/\\/[^\\s/$.?#].[^\\s]*$", message = "Invalid URL format")
    private String originalUrl;
    
    @Pattern(regexp = "^[a-zA-Z0-9-]{3,20}$", message = "Custom alias must be 3-20 characters, alphanumeric and hyphens only")
    private String customAlias;
    
    @Min(value = 1, message = "Expiry days must be at least 1")
    @Max(value = 365, message = "Expiry days must be at most 365")
    private Integer expiryDays;
    
    public ShortenRequest() {}
    
    public ShortenRequest(String originalUrl) {
        this.originalUrl = originalUrl;
    }
    
    public String getOriginalUrl() {
        return originalUrl;
    }
    
    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }
    
    public String getCustomAlias() {
        return customAlias;
    }
    
    public void setCustomAlias(String customAlias) {
        this.customAlias = customAlias;
    }
    
    public Integer getExpiryDays() {
        return expiryDays;
    }
    
    public void setExpiryDays(Integer expiryDays) {
        this.expiryDays = expiryDays;
    }
}
