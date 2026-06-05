package com.urlshortener.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "click_events")
public class ClickEvent {
    @Id
    private String id;
    
    private String shortCode;
    
    private String ipAddress;
    
    private LocalDateTime clickedAt;
    
    public ClickEvent(String shortCode, String ipAddress) {
        this.shortCode = shortCode;
        this.ipAddress = ipAddress;
        this.clickedAt = LocalDateTime.now();
    }
}
