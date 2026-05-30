package com.urlshortener.service;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlServiceTest {

    @Test
    void storesAndReturnsShortUrl() {
        UrlService service = new UrlService("http://localhost:8080/");

        String shortUrl = service.shortenUrl("https://example.com");
        String shortCode = URI.create(shortUrl).getPath().replace("/r/", "");

        assertThat(shortUrl).matches("http://localhost:8080/r/[0-9A-Za-z]{6}");
        assertThat(service.getOriginalUrl(shortCode)).isEqualTo("https://example.com");
    }

    @Test
    void rejectsBlankUrls() {
        UrlService service = new UrlService("http://localhost:8080");

        assertThatThrownBy(() -> service.shortenUrl(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("URL cannot be null or empty");
    }
}
