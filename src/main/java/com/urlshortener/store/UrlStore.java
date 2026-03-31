package com.urlshortener.store;

import com.urlshortener.model.UrlEntry;

import java.util.Optional;

public interface UrlStore {
    boolean exists(String shortCode);
    void save(UrlEntry entry);
    Optional<UrlEntry> findByShortCode(String shortCode);
    long count();
}
