package com.urlshortener.store;

import com.urlshortener.model.UrlEntry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "app.mongodb.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryUrlStore implements UrlStore {

    private final ConcurrentHashMap<String, UrlEntry> store = new ConcurrentHashMap<>();

    @Override
    public boolean exists(String shortCode) {
        return store.containsKey(shortCode);
    }

    @Override
    public void save(UrlEntry entry) {
        store.put(entry.getShortCode(), entry);
    }

    @Override
    public Optional<UrlEntry> findByShortCode(String shortCode) {
        return Optional.ofNullable(store.get(shortCode));
    }

    @Override
    public long count() {
        return store.size();
    }
}
