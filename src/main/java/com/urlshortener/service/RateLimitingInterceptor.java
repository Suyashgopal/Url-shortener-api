package com.urlshortener.service;

import com.urlshortener.exception.RateLimitExceededException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

@Component
public class RateLimitingInterceptor implements HandlerInterceptor {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    private static final int RATE_LIMIT = 20;
    private static final int WINDOW_SECONDS = 60;
    private static final String RATE_LIMIT_PREFIX = "ratelimit:";
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (request.getRequestURI().startsWith("/r/")) {
            String clientIp = getClientIpAddress(request);
            String key = RATE_LIMIT_PREFIX + clientIp;
            
            String currentCount = redisTemplate.opsForValue().get(key);
            int count = currentCount == null ? 0 : Integer.parseInt(currentCount);
            
            if (count >= RATE_LIMIT) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write(
                    "{\"error\":\"Rate limit exceeded\",\"retryAfter\":" + WINDOW_SECONDS + "}"
                );
                return false;
            }
            
            if (count == 0) {
                redisTemplate.opsForValue().set(key, "1", Duration.ofSeconds(WINDOW_SECONDS));
            } else {
                redisTemplate.opsForValue().increment(key);
            }
        }
        
        return true;
    }
    
    private String getClientIpAddress(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty() && !"unknown".equalsIgnoreCase(xForwardedFor)) {
            return xForwardedFor.split(",")[0].trim();
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty() && !"unknown".equalsIgnoreCase(xRealIp)) {
            return xRealIp;
        }
        
        return request.getRemoteAddr();
    }
}
