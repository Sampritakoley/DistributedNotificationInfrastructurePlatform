package com.notifyx.service;

import com.notifyx.api.NotificationRequest;
import com.notifyx.api.NotificationResponse;
import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationStatus;
import com.notifyx.idempotency.IdempotencyService;
import com.notifyx.ratelimit.RateLimiterService;
import com.notifyx.repository.NotificationRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final IdempotencyService idempotencyService;
    private final RateLimiterService rateLimiterService;
    private final MeterRegistry meterRegistry;

    @Transactional
    public NotificationResponse submitNotification(NotificationRequest request) {
        
        // 0. Rate Limiting Check
        if (!rateLimiterService.isAllowed(request.getChannel().name())) {
            meterRegistry.counter("notifications_rate_limited", "channel", request.getChannel().name()).increment();
            throw new IllegalArgumentException("Rate limit exceeded for channel: " + request.getChannel());
        }

        // 1. Fast Redis Idempotency Check
        if (!idempotencyService.checkAndLock(request.getIdempotencyKey())) {
            log.info("Duplicate request intercepted by Redis for key: {}", request.getIdempotencyKey());
            // Fetch the existing notification from the DB to return its status
            return notificationRepository.findByIdempotencyKey(request.getIdempotencyKey())
                    .map(existing -> NotificationResponse.builder()
                            .notificationId(existing.getId())
                            .status(existing.getStatus())
                            .message("Returned existing notification")
                            .build())
                    .orElseThrow(() -> new IllegalStateException("Redis had key but DB did not (race condition)"));
        }

        // 2. DB Fallback Idempotency Check (in case Redis key expired or Redis was down)
        Optional<Notification> existing = notificationRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            log.info("Idempotent request received for key: {}", request.getIdempotencyKey());
            return NotificationResponse.builder()
                    .notificationId(existing.get().getId())
                    .status(existing.get().getStatus())
                    .message("Returned existing notification")
                    .build();
        }

        // 3. Create new Notification
        Notification notification = Notification.builder()
                .idempotencyKey(request.getIdempotencyKey())
                .recipient(request.getRecipient())
                .channel(request.getChannel())
                .priority(request.getPriority())
                .priorityOrder(Notification.toPriorityOrder(request.getPriority()))
                .templateId(request.getTemplateId())
                .payload(request.getPayload())
                .sendAt(request.getSendAt())
                .status(NotificationStatus.ACCEPTED)
                .build();

        try {
            // 4. Persist to DB (Transactional Outbox base)
            Notification saved = notificationRepository.saveAndFlush(notification);
            
            meterRegistry.counter("notifications_received_total", "channel", request.getChannel().name()).increment();
            log.info("Notification ACCEPTED with ID: {}", saved.getId());
            
            // Note: Kafka publishing will be handled asynchronously by an OutboxPoller
            // or we could publish here with a @TransactionalEventListener.
            
            return NotificationResponse.builder()
                    .notificationId(saved.getId())
                    .status(saved.getStatus())
                    .message("Notification accepted for processing")
                    .build();
                    
        } catch (DataIntegrityViolationException e) {
            // Handle race condition where another thread inserted the same idempotency key
            log.warn("Concurrent duplicate request detected for key: {}", request.getIdempotencyKey());
            Notification concurrentExisting = notificationRepository.findByIdempotencyKey(request.getIdempotencyKey())
                    .orElseThrow(() -> new IllegalStateException("Expected to find existing notification after constraint violation"));
            
            return NotificationResponse.builder()
                    .notificationId(concurrentExisting.getId())
                    .status(concurrentExisting.getStatus())
                    .message("Returned existing notification (concurrent)")
                    .build();
        }
    }
}
