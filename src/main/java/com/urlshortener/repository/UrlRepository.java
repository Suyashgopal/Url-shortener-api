package com.urlshortener.repository;

import com.urlshortener.model.UrlEntry;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UrlRepository extends MongoRepository<UrlEntry, String> {
}
