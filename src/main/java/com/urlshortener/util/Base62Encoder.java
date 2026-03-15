package com.urlshortener.util;

import com.urlshortener.repository.UrlRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Random;

@Component
public class Base62Encoder {
    
    private static final String CHARSET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int BASE = CHARSET.length();
    private static final int SHORT_CODE_LENGTH = 6;
    private static final int MAX_RETRIES = 5;
    
    @Autowired
    private UrlRepository urlRepository;
    
    private final Random random = new Random();
    
    public String encode(long num) {
        if (num == 0) {
            return String.valueOf(CHARSET.charAt(0));
        }
        
        StringBuilder sb = new StringBuilder();
        while (num > 0) {
            sb.append(CHARSET.charAt((int) (num % BASE)));
            num /= BASE;
        }
        
        return sb.reverse().toString();
    }
    
    public long decode(String str) {
        long num = 0;
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            int val = CHARSET.indexOf(c);
            if (val == -1) {
                throw new IllegalArgumentException("Invalid character in Base62 string: " + c);
            }
            num = num * BASE + val;
        }
        return num;
    }
    
    public String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
            String code = generateRandomCode();
            if (!urlRepository.existsByShortCode(code)) {
                return code;
            }
        }
        throw new RuntimeException("Failed to generate unique short code after " + MAX_RETRIES + " attempts");
    }
    
    private String generateRandomCode() {
        StringBuilder sb = new StringBuilder(SHORT_CODE_LENGTH);
        for (int i = 0; i < SHORT_CODE_LENGTH; i++) {
            sb.append(CHARSET.charAt(random.nextInt(BASE)));
        }
        return sb.toString();
    }
    
    public boolean isValidShortCode(String code) {
        if (code == null || code.length() != SHORT_CODE_LENGTH) {
            return false;
        }
        
        for (char c : code.toCharArray()) {
            if (CHARSET.indexOf(c) == -1) {
                return false;
            }
        }
        
        return true;
    }
}
