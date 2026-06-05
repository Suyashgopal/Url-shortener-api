package com.urlshortener.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.exception.DuplicateAliasException;
import com.urlshortener.service.ClickTrackingService;
import com.urlshortener.service.UrlService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UrlControllerTest {

    @Mock
    private UrlService urlService;

    @Mock
    private ClickTrackingService clickTrackingService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        UrlController controller = new UrlController(urlService, clickTrackingService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private String json(Map<String, String> body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    @Test
    void shortenReturnsShortUrl() throws Exception {
        when(urlService.shortenUrl(eq("https://example.com"), any()))
                .thenReturn("http://localhost:8080/abc123");

        mockMvc.perform(post("/shorten")
                        .contentType("application/json")
                        .content(json(Map.of("url", "https://example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/abc123"))
                .andExpect(jsonPath("$.originalUrl").value("https://example.com"));
    }

    @Test
    void shortenRejectsMissingUrl() throws Exception {
        mockMvc.perform(post("/shorten")
                        .contentType("application/json")
                        .content(json(Map.of("alias", "myAlias"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("URL is required"));
    }

    @Test
    void shortenReturnsConflictForDuplicateAlias() throws Exception {
        when(urlService.shortenUrl(anyString(), eq("taken")))
                .thenThrow(new DuplicateAliasException("Alias already taken"));

        mockMvc.perform(post("/shorten")
                        .contentType("application/json")
                        .content(json(Map.of("url", "https://example.com", "alias", "taken"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Alias already taken"));
    }

    @Test
    void shortenReturnsBadRequestForInvalidUrl() throws Exception {
        when(urlService.shortenUrl(anyString(), any()))
                .thenThrow(new IllegalArgumentException("Please enter a valid URL starting with http:// or https://"));

        mockMvc.perform(post("/shorten")
                        .contentType("application/json")
                        .content(json(Map.of("url", "ftp://example.com"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void redirectReturnsFoundWithLocation() throws Exception {
        when(urlService.getOriginalUrl("abc123")).thenReturn("https://example.com");

        mockMvc.perform(get("/abc123"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));

        verify(clickTrackingService).trackClick(eq("abc123"), anyString());
        verify(urlService).incrementClickCount("abc123");
    }

    @Test
    void redirectReturnsNotFoundForUnknownCode() throws Exception {
        when(urlService.getOriginalUrl("missing")).thenReturn(null);

        mockMvc.perform(get("/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Short URL not found"));
    }

    @Test
    void redirectRejectsInvalidShortCodeFormat() throws Exception {
        mockMvc.perform(get("/ab"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid short code format"));
    }

    @Test
    void infoReturnsRunningStatus() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("running"));
    }
}
