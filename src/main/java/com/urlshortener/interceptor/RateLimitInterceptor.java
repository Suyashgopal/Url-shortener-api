package com.urlshortener.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitInterceptor implements HandlerInterceptor {
    
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Value("${ratelimit.requests}")
    private int rateLimitRequests;
    
    @Value("${ratelimit.window}")
    private int rateLimitWindow;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String clientIp = request.getRemoteAddr();
        String key = "ratelimit:" + clientIp;
        long currentTime = System.currentTimeMillis();
        long windowStart = currentTime - (rateLimitWindow * 1000L);
        
        // Remove expired entries
        redisTemplate.opsForZSet().removeRangeByScore(key, 0, windowStart);
        
        // Count current requests
        Long currentRequests = redisTemplate.opsForZSet().size(key);
        
        if (currentRequests != null && currentRequests >= rateLimitRequests) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Rate limit exceeded. Try again later.");
            
            response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
            return false;
        }
        
        // Add current request
        redisTemplate.opsForZSet().add(key, String.valueOf(currentTime), currentTime);
        redisTemplate.expire(key, Duration.ofSeconds(rateLimitWindow));
        
        return true;
    }
}
