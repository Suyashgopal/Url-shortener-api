package com.urlshortener.service;

import com.urlshortener.exception.DuplicateAliasException;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.UrlMappingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    private static final String BASE_URL = "http://localhost:8080";

    @Mock
    private UrlMappingRepository urlMappingRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private UrlService urlService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(urlService, "baseUrl", BASE_URL);
    }

    @Test
    void generatesShortUrlWithSixCharCode() {
        when(urlMappingRepository.existsByShortCode(anyString())).thenReturn(false);

        String shortUrl = urlService.shortenUrl("https://example.com", null);

        assertThat(shortUrl).matches("http://localhost:8080/[a-zA-Z0-9]{6}");
        verify(urlMappingRepository).save(any(UrlMapping.class));
    }

    @Test
    void persistsTrimmedOriginalUrlAndGeneratedCode() {
        when(urlMappingRepository.existsByShortCode(anyString())).thenReturn(false);
        ArgumentCaptor<UrlMapping> captor = ArgumentCaptor.forClass(UrlMapping.class);

        urlService.shortenUrl("  https://example.com/path  ", null);

        verify(urlMappingRepository).save(captor.capture());
        UrlMapping saved = captor.getValue();
        assertThat(saved.getOriginalUrl()).isEqualTo("https://example.com/path");
        assertThat(saved.getShortCode()).matches("[a-zA-Z0-9]{6}");
    }

    @Test
    void usesCustomAliasWhenProvided() {
        when(urlMappingRepository.existsByShortCode("myAlias")).thenReturn(false);

        String shortUrl = urlService.shortenUrl("https://example.com", "myAlias");

        assertThat(shortUrl).isEqualTo("http://localhost:8080/myAlias");
    }

    @Test
    void rejectsNullUrl() {
        assertThatThrownBy(() -> urlService.shortenUrl(null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("URL is required");
        verify(urlMappingRepository, never()).save(any());
    }

    @Test
    void rejectsBlankUrl() {
        assertThatThrownBy(() -> urlService.shortenUrl("   ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("URL is required");
    }

    @Test
    void rejectsNonHttpProtocol() {
        assertThatThrownBy(() -> urlService.shortenUrl("ftp://example.com", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http:// or https://");
    }

    @Test
    void rejectsMalformedUrl() {
        assertThatThrownBy(() -> urlService.shortenUrl("not a url", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http:// or https://");
    }

    @Test
    void rejectsUrlExceedingMaxLength() {
        String longUrl = "https://example.com/" + "a".repeat(2048);
        assertThatThrownBy(() -> urlService.shortenUrl(longUrl, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2048");
    }

    @Test
    void rejectsAliasThatIsTooShort() {
        assertThatThrownBy(() -> urlService.shortenUrl("https://example.com", "ab"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("4-20 alphanumeric");
    }

    @Test
    void rejectsAliasWithSpecialCharacters() {
        assertThatThrownBy(() -> urlService.shortenUrl("https://example.com", "bad-alias!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("4-20 alphanumeric");
    }

    @Test
    void rejectsDuplicateAlias() {
        when(urlMappingRepository.existsByShortCode("taken")).thenReturn(true);

        assertThatThrownBy(() -> urlService.shortenUrl("https://example.com", "taken"))
                .isInstanceOf(DuplicateAliasException.class)
                .hasMessage("Alias already taken");
        verify(urlMappingRepository, never()).save(any());
    }

    @Test
    void throwsWhenUniqueCodeCannotBeGenerated() {
        when(urlMappingRepository.existsByShortCode(anyString())).thenReturn(true);

        assertThatThrownBy(() -> urlService.shortenUrl("https://example.com", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unique short code");
    }

    @Test
    void getOriginalUrlReturnsStoredUrl() {
        UrlMapping mapping = new UrlMapping("abc123", "https://example.com");
        when(urlMappingRepository.findByShortCode("abc123")).thenReturn(Optional.of(mapping));

        assertThat(urlService.getOriginalUrl("abc123")).isEqualTo("https://example.com");
    }

    @Test
    void getOriginalUrlReturnsNullWhenNotFound() {
        when(urlMappingRepository.findByShortCode("missing")).thenReturn(Optional.empty());

        assertThat(urlService.getOriginalUrl("missing")).isNull();
    }
}
