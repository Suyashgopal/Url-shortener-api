package com.urlshortener.repository;

import com.urlshortener.model.ClickEvent;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ClickEventRepository extends MongoRepository<ClickEvent, String> {
    
    List<ClickEvent> findByShortCode(String shortCode);
    
    List<ClickEvent> findByShortCodeAndTimestampBetween(String shortCode, Instant start, Instant end);
    
    @Query(value = "{ 'shortCode' : ?0 }", count = true)
    long countByShortCode(String shortCode);
    
    @Query(value = "{ 'timestamp' : { $gte: ?0 } }", count = true)
    long countByTimestampAfter(Instant timestamp);
    
    @Query(value = "{}", count = true)
    long countAll();
}
