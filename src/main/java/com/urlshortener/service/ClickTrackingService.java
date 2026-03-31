package com.urlshortener.service;

import com.urlshortener.model.ClickEvent;
import com.urlshortener.repository.ClickEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.mongodb.enabled", havingValue = "true")
public class ClickTrackingService {

    private static final Logger log = LoggerFactory.getLogger(ClickTrackingService.class);
    private final ClickEventRepository clickEventRepository;

    public ClickTrackingService(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;
    }

    @Async
    public void track(String shortCode, String ip) {
        try {
            clickEventRepository.save(new ClickEvent(shortCode, ip));
        } catch (Exception e) {
            log.warn("Failed to track click for {}: {}", shortCode, e.getMessage());
        }
    }
}
