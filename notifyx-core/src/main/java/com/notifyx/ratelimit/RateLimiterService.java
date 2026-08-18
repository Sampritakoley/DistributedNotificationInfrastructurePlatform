package com.notifyx.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimiterService {

    private final StringRedisTemplate redisTemplate;

    // 100 requests per minute per channel
    private static final int MAX_REQUESTS = 100;
    private static final long WINDOW_SECONDS = 60;

    /**
     * Fixed Window Counter algorithm using Redis INCR and EXPIRE.
     * 
     * @param channel The notification channel (e.g. EMAIL, SMS)
     * @return true if allowed, false if rate limited
     */
    public boolean isAllowed(String channel) {
        long currentWindow = Instant.now().getEpochSecond() / WINDOW_SECONDS;
        String key = "ratelimit:" + channel + ":" + currentWindow;

        try {
            Long count = redisTemplate.opsForValue().increment(key);
            
            if (count != null && count == 1) {
                // First request in this window, set expiration
                redisTemplate.expire(key, WINDOW_SECONDS, TimeUnit.SECONDS);
            }

            if (count != null && count > MAX_REQUESTS) {
                log.warn("Rate limit exceeded for channel: {}. Count: {}", channel, count);
                return false;
            }
            return true;
        } catch (Exception e) {
            // Fail open if Redis is down
            log.error("Redis unavailable for rate limiting. Failing open.", e);
            return true;
        }
    }
}
