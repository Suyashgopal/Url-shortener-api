package com.urlshortener.util;

import com.urlshortener.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Base62EncoderTest {

    @Mock
    private UrlRepository urlRepository;

    @InjectMocks
    private Base62Encoder base62Encoder;

    @Test
    void encode_decode_roundTrip() {
        long num = 123456789L;
        String encoded = base62Encoder.encode(num);
        long decoded = base62Encoder.decode(encoded);
        
        assertEquals(num, decoded);
    }

    @Test
    void encode_zero() {
        String result = base62Encoder.encode(0);
        assertEquals("0", result);
    }

    @Test
    void decode_invalidCharacter() {
        assertThrows(IllegalArgumentException.class, () -> {
            base62Encoder.decode("abc@def");
        });
    }

    @Test
    void generateUniqueCode_returns6CharString() {
        when(urlRepository.existsByShortCode(anyString())).thenReturn(false);
        
        String code = base62Encoder.generateUniqueCode();
        
        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(base62Encoder.isValidShortCode(code));
    }

    @Test
    void generateUniqueCode_collisionHandled() {
        when(urlRepository.existsByShortCode(anyString()))
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(false);
        
        String code = base62Encoder.generateUniqueCode();
        
        assertNotNull(code);
        assertEquals(6, code.length());
        verify(urlRepository, times(3)).existsByShortCode(anyString());
    }

    @Test
    void generateUniqueCode_maxRetriesExceeded() {
        when(urlRepository.existsByShortCode(anyString())).thenReturn(true);
        
        assertThrows(RuntimeException.class, () -> {
            base62Encoder.generateUniqueCode();
        });
        
        verify(urlRepository, times(5)).existsByShortCode(anyString());
    }

    @Test
    void isValidShortCode_validCode() {
        assertTrue(base62Encoder.isValidShortCode("abc123"));
        assertTrue(base62Encoder.isValidShortCode("ABCdef"));
        assertTrue(base62Encoder.isValidShortCode("0a1B2c"));
    }

    @Test
    void isValidShortCode_invalidCode() {
        assertFalse(base62Encoder.isValidShortCode(null));
        assertFalse(base62Encoder.isValidShortCode("abc12"));
        assertFalse(base62Encoder.isValidShortCode("abc1234"));
        assertFalse(base62Encoder.isValidShortCode("abc@12"));
    }

    @Test
    void encode_decode_largeNumber() {
        long largeNum = Long.MAX_VALUE;
        String encoded = base62Encoder.encode(largeNum);
        long decoded = base62Encoder.decode(encoded);
        
        assertEquals(largeNum, decoded);
    }
}
