package com.notifyx.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final StringRedisTemplate redisTemplate;
    
    // Key prefix to prevent collisions
    private static final String IDEMPOTENCY_PREFIX = "idem:notify:";
    
    // Retain idempotency keys in Redis for 24 hours
    private static final Duration TTL = Duration.ofHours(24);

    /**
     * Attempts to acquire an idempotency lock for the given key.
     * 
     * @param idempotencyKey the unique key provided by the client
     * @return true if the lock was acquired (this is a new request), 
     *         false if the key already exists (this is a duplicate)
     */
    public boolean checkAndLock(String idempotencyKey) {
        String key = IDEMPOTENCY_PREFIX + idempotencyKey;
        
        try {
            // SETNX (Set if Not eXists) is atomic
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, "LOCKED", TTL);
            return Boolean.TRUE.equals(acquired);
        } catch (Exception e) {
            log.error("Redis is unavailable, falling back to database constraints for idempotency key: {}", idempotencyKey, e);
            // If Redis is down, we fail open here and let the DB UNIQUE constraint catch the duplicate
            return true; 
        }
    }
}
