package com.urlshortener.repository;

import com.urlshortener.model.UrlMapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UrlRepository extends MongoRepository<UrlMapping, String> {
    
    Optional<UrlMapping> findByShortCode(String shortCode);
    
    Optional<UrlMapping> findByCustomAlias(String customAlias);
    
    boolean existsByShortCode(String shortCode);
    
    boolean existsByCustomAlias(String customAlias);
    
    Page<UrlMapping> findByUserId(String userId, Pageable pageable);
    
    Page<UrlMapping> findByUserIdAndActive(String userId, boolean active, Pageable pageable);
    
    List<UrlMapping> findByUserIdAndActive(String userId, boolean active);
    
    Page<UrlMapping> findAll(Pageable pageable);
    
    Page<UrlMapping> findByActive(boolean active, Pageable pageable);
    
    @Query(value = "{ 'userId' : ?0, 'active' : ?1 }", count = true)
    long countByUserIdAndActive(String userId, boolean active);
    
    @Query(value = "{ 'active' : true }", count = true)
    long countByActiveTrue();
}
