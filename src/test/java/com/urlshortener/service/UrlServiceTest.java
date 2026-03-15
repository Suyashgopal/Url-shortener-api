package com.urlshortener.service;

import com.urlshortener.dto.ShortenRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.exception.UrlExpiredException;
import com.urlshortener.exception.UrlNotFoundException;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.UrlRepository;
import com.urlshortener.util.Base62Encoder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import javax.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private ClickEventRepository clickEventRepository;

    @Mock
    private Base62Encoder base62Encoder;

    @Mock
    private HttpServletRequest request;

    @InjectMocks
    private UrlService urlService;

    private UrlMapping testUrlMapping;
    private ShortenRequest shortenRequest;

    @BeforeEach
    void setUp() {
        testUrlMapping = new UrlMapping();
        testUrlMapping.setId("1");
        testUrlMapping.setOriginalUrl("https://example.com");
        testUrlMapping.setShortCode("abc123");
        testUrlMapping.setUserId("user1");
        testUrlMapping.setClickCount(10L);
        testUrlMapping.setActive(true);
        testUrlMapping.setCreatedAt(Instant.now());

        shortenRequest = new ShortenRequest("https://example.com");
    }

    @Test
    void shortenUrl_success() {
        when(base62Encoder.generateUniqueCode()).thenReturn("abc123");
        when(urlRepository.save(any(UrlMapping.class))).thenReturn(testUrlMapping);

        UrlResponse response = urlService.shortenUrl(shortenRequest, "user1");

        assertNotNull(response);
        assertEquals("abc123", response.getShortCode());
        assertEquals("https://example.com", response.getOriginalUrl());
        verify(urlRepository).save(any(UrlMapping.class));
    }

    @Test
    void shortenUrl_customAlias_alreadyTaken_throwsException() {
        shortenRequest.setCustomAlias("mylink");
        when(urlRepository.existsByCustomAlias("mylink")).thenReturn(true);

        assertThrows(RuntimeException.class, () -> {
            urlService.shortenUrl(shortenRequest, "user1");
        });
    }

    @Test
    void redirect_success_cacheHit() {
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.of(testUrlMapping));

        String originalUrl = urlService.getOriginalUrl("abc123");

        assertEquals("https://example.com", originalUrl);
        verify(urlRepository).findByShortCode("abc123");
    }

    @Test
    void redirect_success_cacheMiss_savesToCache() {
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.empty());
        when(urlRepository.findByCustomAlias("abc123")).thenReturn(Optional.of(testUrlMapping));

        String originalUrl = urlService.getOriginalUrl("abc123");

        assertEquals("https://example.com", originalUrl);
        verify(urlRepository).findByShortCode("abc123");
        verify(urlRepository).findByCustomAlias("abc123");
    }

    @Test
    void redirect_expiredUrl_throwsUrlExpiredException() {
        testUrlMapping.setExpiresAt(Instant.now().minusSeconds(3600));
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.of(testUrlMapping));

        assertThrows(UrlExpiredException.class, () -> {
            urlService.getOriginalUrl("abc123");
        });
    }

    @Test
    void redirect_inactiveUrl_throwsUrlNotFoundException() {
        testUrlMapping.setActive(false);
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.of(testUrlMapping));

        assertThrows(UrlNotFoundException.class, () -> {
            urlService.getOriginalUrl("abc123");
        });
    }

    @Test
    void deleteUrl_notOwner_throwsAccessDeniedException() {
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.of(testUrlMapping));

        assertThrows(RuntimeException.class, () -> {
            urlService.deleteUrl("abc123", "differentUser");
        });
    }

    @Test
    void getUserUrls_success() {
        Pageable pageable = PageRequest.of(0, 10);
        List<UrlMapping> urls = Arrays.asList(testUrlMapping);
        Page<UrlMapping> urlPage = new PageImpl<>(urls, pageable, 1);
        
        when(urlRepository.findByUserId("user1", pageable)).thenReturn(urlPage);

        Page<UrlResponse> response = urlService.getUserUrls("user1", 0, 10, null);

        assertNotNull(response);
        assertEquals(1, response.getTotalElements());
        assertEquals("abc123", response.getContent().get(0).getShortCode());
    }

    @Test
    void incrementClickCount_success() {
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.of(testUrlMapping));
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");

        urlService.incrementClickCount("abc123", request);

        verify(urlRepository).save(testUrlMapping);
        verify(clickEventRepository).save(any(ClickEvent.class));
    }

    @Test
    void getUrlByShortCode_success() {
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.of(testUrlMapping));

        UrlResponse response = urlService.getUrlByShortCode("abc123", "user1");

        assertNotNull(response);
        assertEquals("abc123", response.getShortCode());
        assertEquals("https://example.com", response.getOriginalUrl());
    }

    @Test
    void getUrlByShortCode_notFound_throwsException() {
        when(urlRepository.findByShortCode("abc123")).thenReturn(Optional.empty());
        when(urlRepository.findByCustomAlias("abc123")).thenReturn(Optional.empty());

        assertThrows(UrlNotFoundException.class, () -> {
            urlService.getUrlByShortCode("abc123", "user1");
        });
    }
}
