package com.urlshortener.service;

import com.urlshortener.exception.DuplicateAliasException;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.UrlMappingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.net.URL;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Optional;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@Service
@RequiredArgsConstructor
@Slf4j
public class UrlService {
    
    private static final String BASE62_CHARSET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int SHORT_CODE_LENGTH = 6;
    private static final int MAX_RETRIES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();
    
    private final UrlMappingRepository urlMappingRepository;
    
    @Autowired
    private MongoTemplate mongoTemplate;
    
    @Value("${app.base-url}")
    private String baseUrl;
    
    public String shortenUrl(String originalUrl, String alias) {
        // Validate original URL
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("URL is required");
        }
        
        // Validate URL format and protocol
        try {
            URL url = new URL(originalUrl.trim());
            if (!url.getProtocol().equals("http") && !url.getProtocol().equals("https")) {
                throw new IllegalArgumentException("Please enter a valid URL starting with http:// or https://");
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Please enter a valid URL starting with http:// or https://");
        }
        
        // Validate URL length
        if (originalUrl.length() > 2048) {
            throw new IllegalArgumentException("URL must not exceed 2048 characters");
        }
        
        String shortCode;
        
        if (alias != null && !alias.trim().isEmpty()) {
            // Validate alias format
            if (!alias.matches("[a-zA-Z0-9]{4,20}")) {
                throw new IllegalArgumentException("Alias must be 4-20 alphanumeric characters");
            }
            
            // Check if alias already exists
            if (urlMappingRepository.existsByShortCode(alias)) {
                throw new DuplicateAliasException("Alias already taken");
            }
            
            shortCode = alias;
        } else {
            // Generate random short code
            shortCode = generateUniqueShortCode();
        }
        
        // Save to database
        UrlMapping urlMapping = new UrlMapping(shortCode, originalUrl.trim());
        urlMappingRepository.save(urlMapping);
        
        log.info("Created short URL: {} -> {}", shortCode, originalUrl);
        
        return baseUrl + "/" + shortCode;
    }
    
    @Cacheable(value = "urls", key = "#shortCode", unless = "#result == null")
    public String getOriginalUrl(String shortCode) {
        Optional<UrlMapping> urlMapping = urlMappingRepository.findByShortCode(shortCode);
        return urlMapping.map(UrlMapping::getOriginalUrl).orElse(null);
    }
    
    @Async
    public void incrementClickCount(String shortCode) {
        mongoTemplate.updateFirst(
            query(where("shortCode").is(shortCode)),
            new Update().inc("clickCount", 1),
            UrlMapping.class
        );
    }
    
    private String generateUniqueShortCode() {
        for (int i = 0; i < MAX_RETRIES; i++) {
            String shortCode = generateShortCode();
            if (!urlMappingRepository.existsByShortCode(shortCode)) {
                return shortCode;
            }
        }
        throw new IllegalStateException("Could not generate a unique short code. Please try again.");
    }
    
    private String generateShortCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SHORT_CODE_LENGTH; i++) {
            sb.append(BASE62_CHARSET.charAt(RANDOM.nextInt(BASE62_CHARSET.length())));
        }
        return sb.toString();
    }
}
