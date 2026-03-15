package com.urlshortener.service;

import com.urlshortener.dto.ShortenRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.exception.UrlExpiredException;
import com.urlshortener.exception.UrlNotFoundException;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.UrlRepository;
import com.urlshortener.util.Base62Encoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class UrlService {
    
    @Autowired
    private UrlRepository urlRepository;
    
    @Autowired
    private ClickEventRepository clickEventRepository;
    
    @Autowired
    private Base62Encoder base62Encoder;
    
    @Value("${app.base-url}")
    private String baseUrl;
    
    public UrlResponse shortenUrl(ShortenRequest request, String userId) {
        String shortCode;
        
        if (request.getCustomAlias() != null) {
            if (urlRepository.existsByCustomAlias(request.getCustomAlias())) {
                throw new RuntimeException("Custom alias already taken");
            }
            shortCode = request.getCustomAlias();
        } else {
            shortCode = base62Encoder.generateUniqueCode();
        }
        
        UrlMapping urlMapping = new UrlMapping();
        urlMapping.setOriginalUrl(request.getOriginalUrl());
        urlMapping.setShortCode(shortCode);
        urlMapping.setUserId(userId);
        
        if (request.getCustomAlias() != null) {
            urlMapping.setCustomAlias(request.getCustomAlias());
        }
        
        if (request.getExpiryDays() != null) {
            urlMapping.setExpiresAt(Instant.now().plusSeconds(request.getExpiryDays() * 86400L));
        }
        
        urlRepository.save(urlMapping);
        
        return new UrlResponse(
                shortCode,
                baseUrl + "/r/" + shortCode,
                request.getOriginalUrl(),
                urlMapping.getExpiresAt(),
                urlMapping.getCreatedAt(),
                urlMapping.getClickCount(),
                urlMapping.isActive(),
                urlMapping.getCustomAlias()
        );
    }
    
    @Cacheable(value = "urlCache", key = "#shortCode")
    public String getOriginalUrl(String shortCode) {
        Optional<UrlMapping> mapping = urlRepository.findByShortCode(shortCode);
        if (mapping.isEmpty()) {
            mapping = urlRepository.findByCustomAlias(shortCode);
        }
        
        if (mapping.isEmpty() || !mapping.get().isActive()) {
            throw new UrlNotFoundException("Short URL not found: " + shortCode);
        }
        
        UrlMapping urlMapping = mapping.get();
        
        if (urlMapping.isExpired()) {
            throw new UrlExpiredException("URL has expired: " + shortCode);
        }
        
        return urlMapping.getOriginalUrl();
    }
    
    public void incrementClickCount(String shortCode, HttpServletRequest request) {
        Optional<UrlMapping> mapping = urlRepository.findByShortCode(shortCode);
        if (mapping.isEmpty()) {
            mapping = urlRepository.findByCustomAlias(shortCode);
        }
        
        mapping.ifPresent(urlMapping -> {
            urlMapping.incrementClickCount();
            urlRepository.save(urlMapping);
            
            trackClickAsync(shortCode, request);
        });
    }
    
    @Async
    public void trackClickAsync(String shortCode, HttpServletRequest request) {
        ClickEvent clickEvent = new ClickEvent();
        clickEvent.setShortCode(shortCode);
        clickEvent.setIpAddress(getClientIpAddress(request));
        clickEvent.setUserAgent(request.getHeader("User-Agent"));
        
        clickEventRepository.save(clickEvent);
    }
    
    public Page<UrlResponse> getUserUrls(String userId, int page, int size, Boolean active) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        
        Page<UrlMapping> urlMappings;
        if (active != null) {
            urlMappings = urlRepository.findByUserIdAndActive(userId, active, pageable);
        } else {
            urlMappings = urlRepository.findByUserId(userId, pageable);
        }
        
        return urlMappings.map(this::convertToUrlResponse);
    }
    
    public UrlResponse getUrlByShortCode(String shortCode, String userId) {
        Optional<UrlMapping> mapping = urlRepository.findByShortCode(shortCode);
        if (mapping.isEmpty()) {
            mapping = urlRepository.findByCustomAlias(shortCode);
        }
        
        if (mapping.isEmpty()) {
            throw new UrlNotFoundException("Short URL not found: " + shortCode);
        }
        
        UrlMapping urlMapping = mapping.get();
        
        if (!urlMapping.getUserId().equals(userId) && !isAdmin(userId)) {
            throw new RuntimeException("Access denied");
        }
        
        return convertToUrlResponse(urlMapping);
    }
    
    @CacheEvict(value = "urlCache", key = "#shortCode")
    public void deleteUrl(String shortCode, String userId) {
        Optional<UrlMapping> mapping = urlRepository.findByShortCode(shortCode);
        if (mapping.isEmpty()) {
            mapping = urlRepository.findByCustomAlias(shortCode);
        }
        
        if (mapping.isEmpty()) {
            throw new UrlNotFoundException("Short URL not found: " + shortCode);
        }
        
        UrlMapping urlMapping = mapping.get();
        
        if (!urlMapping.getUserId().equals(userId) && !isAdmin(userId)) {
            throw new RuntimeException("Access denied");
        }
        
        urlRepository.delete(urlMapping);
    }
    
    @CacheEvict(value = "urlCache", key = "#shortCode")
    public void deactivateUrl(String shortCode, String userId) {
        Optional<UrlMapping> mapping = urlRepository.findByShortCode(shortCode);
        if (mapping.isEmpty()) {
            mapping = urlRepository.findByCustomAlias(shortCode);
        }
        
        if (mapping.isEmpty()) {
            throw new UrlNotFoundException("Short URL not found: " + shortCode);
        }
        
        UrlMapping urlMapping = mapping.get();
        
        if (!urlMapping.getUserId().equals(userId) && !isAdmin(userId)) {
            throw new RuntimeException("Access denied");
        }
        
        urlMapping.setActive(false);
        urlRepository.save(urlMapping);
    }
    
    public Page<UrlResponse> getAllUrls(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<UrlMapping> urlMappings = urlRepository.findAll(pageable);
        
        return urlMappings.map(this::convertToUrlResponse);
    }
    
    private UrlResponse convertToUrlResponse(UrlMapping urlMapping) {
        return new UrlResponse(
                urlMapping.getShortCode(),
                baseUrl + "/r/" + urlMapping.getShortCode(),
                urlMapping.getOriginalUrl(),
                urlMapping.getExpiresAt(),
                urlMapping.getCreatedAt(),
                urlMapping.getClickCount(),
                urlMapping.isActive(),
                urlMapping.getCustomAlias()
        );
    }
    
    private String getClientIpAddress(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty() && !"unknown".equalsIgnoreCase(xForwardedFor)) {
            return xForwardedFor.split(",")[0].trim();
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty() && !"unknown".equalsIgnoreCase(xRealIp)) {
            return xRealIp;
        }
        
        return request.getRemoteAddr();
    }
    
    private boolean isAdmin(String userId) {
        return false;
    }
}
