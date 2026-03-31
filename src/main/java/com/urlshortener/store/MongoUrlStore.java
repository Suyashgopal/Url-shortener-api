package com.urlshortener.store;

import com.urlshortener.model.UrlEntry;
import com.urlshortener.repository.UrlRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.mongodb.enabled", havingValue = "true")
public class MongoUrlStore implements UrlStore {

    private final UrlRepository repository;

    public MongoUrlStore(UrlRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean exists(String shortCode) {
        return repository.existsById(shortCode);
    }

    @Override
    public void save(UrlEntry entry) {
        repository.save(entry);
    }

    @Override
    public Optional<UrlEntry> findByShortCode(String shortCode) {
        return repository.findById(shortCode);
    }

    @Override
    public long count() {
        return repository.count();
    }
}
