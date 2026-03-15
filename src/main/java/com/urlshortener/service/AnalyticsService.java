package com.urlshortener.service;

import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.UrlRepository;
import com.urlshortener.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Service
public class AnalyticsService {
    
    @Autowired
    private UrlRepository urlRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private ClickEventRepository clickEventRepository;
    
    @Cacheable(value = "analyticsCache", key = "'platformStats'")
    public Map<String, Long> getPlatformStats() {
        Map<String, Long> stats = new HashMap<>();
        
        stats.put("totalUrls", urlRepository.count());
        stats.put("totalUsers", userRepository.count());
        stats.put("totalClicks", clickEventRepository.countAll());
        stats.put("activeUrls", urlRepository.countByActiveTrue());
        
        return stats;
    }
    
    @Cacheable(value = "analyticsCache", key = "#shortCode")
    public Long getClickCount(String shortCode) {
        return clickEventRepository.countByShortCode(shortCode);
    }
    
    public Map<String, Object> getUrlAnalytics(String shortCode) {
        Map<String, Object> analytics = new HashMap<>();
        
        analytics.put("clickCount", clickEventRepository.countByShortCode(shortCode));
        analytics.put("recentClicks", clickEventRepository.findByShortCode(shortCode).size());
        
        return analytics;
    }
    
    public Map<String, Object> getUserStats(String userId) {
        Map<String, Object> stats = new HashMap<>();
        
        stats.put("totalUrls", urlRepository.countByUserIdAndActive(userId, true));
        stats.put("inactiveUrls", urlRepository.countByUserIdAndActive(userId, false));
        
        return stats;
    }
}
