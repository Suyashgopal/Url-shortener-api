package com.urlshortener.service;

import com.urlshortener.model.ClickEvent;
import com.urlshortener.repository.ClickEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClickTrackingService {
    
    private final ClickEventRepository clickEventRepository;
    
    @Async
    public void trackClick(String shortCode, String ipAddress) {
        try {
            ClickEvent clickEvent = new ClickEvent(shortCode, ipAddress);
            clickEventRepository.save(clickEvent);
            log.debug("Tracked click for short code: {} from IP: {}", shortCode, ipAddress);
        } catch (Exception e) {
            log.error("Failed to track click for short code: {}", shortCode, e);
        }
    }
}
