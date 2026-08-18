package com.notifyx.messaging;

import com.notifyx.config.KafkaConfig;
import com.notifyx.domain.DeliveryAttempt;
import com.notifyx.domain.DeliveryStatus;
import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationStatus;
import com.notifyx.provider.NotificationProvider;
import com.notifyx.provider.ProviderManager;
import com.notifyx.repository.NotificationRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    private final ProviderManager providerManager;
    private final NotificationRepository notificationRepository;
    private final MeterRegistry meterRegistry;

    /**
     * Consumes notification events from Kafka.
     *
     * Retry strategy (non-blocking — uses separate retry topics):
     *   Attempt 1  → immediate
     *   Attempt 2  → 1 s delay
     *   Attempt 3  → 2 s delay
     *   Attempt 4  → 4 s delay
     *   → DLQ after 4 failed attempts
     *
     * NOTE: @Transactional is intentionally NOT placed on this method.
     * Combining @RetryableTopic with @Transactional on the same listener
     * causes the transaction to span across the retry delay, which is incorrect.
     * DB updates are done via dedicated transactional service calls below.
     */
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2.0),
            autoCreateTopics = "true"
    )
    @KafkaListener(
            topics = {KafkaConfig.TOPIC_EMAIL, KafkaConfig.TOPIC_SMS, KafkaConfig.TOPIC_PUSH},
            groupId = "notifyx-group"
    )
    public void consume(Notification event, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.info("Received notification event for ID: {} on topic: {}", event.getId(), topic);

        // Reload from DB — ensures we always work on the latest version
        Notification notification = notificationRepository.findById(event.getId())
                .orElseThrow(() -> new IllegalStateException("Notification not found in DB: " + event.getId()));

        // Idempotency guard — skip if already in a terminal state
        if (isTerminal(notification.getStatus())) {
            log.info("Notification {} already in terminal state {}. Skipping.", notification.getId(), notification.getStatus());
            return;
        }

        // Transition to PROCESSING
        updateStatus(notification, NotificationStatus.PROCESSING);

        // Attempt delivery via provider (with circuit-breaker + failover inside ProviderManager)
        NotificationProvider successfulProvider;
        try {
            successfulProvider = providerManager.getProviderAndSend(notification);
        } catch (Exception e) {
            log.error("All providers failed for notification {}. Will retry.", notification.getId(), e);
            // Throwing here causes @RetryableTopic to re-queue the message after backoff
            throw new RuntimeException("Provider failure — triggering retry", e);
        }

        // Record the successful delivery attempt
        DeliveryAttempt attempt = DeliveryAttempt.builder()
                .providerName(successfulProvider.getProviderName())
                .status(DeliveryStatus.SUCCESS)
                .attemptNumber(notification.getRetryCount() + 1)
                .build();

        notification.addDeliveryAttempt(attempt);
        notification.setStatus(NotificationStatus.SENT);

        notificationRepository.save(notification);

        meterRegistry.counter("notifications_sent_total",
                "channel", notification.getChannel().name(),
                "provider", successfulProvider.getProviderName()
        ).increment();

        log.info("Notification {} sent successfully via {}", notification.getId(), successfulProvider.getProviderName());
    }

    /**
     * Dead-Letter Topic handler. Called after all retry attempts are exhausted.
     */
    @DltHandler
    @Transactional
    public void handleDlt(Notification event, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.error("Notification {} landed in DLT topic: {} — marking as DLQ.", event.getId(), topic);

        Notification notification = notificationRepository.findById(event.getId())
                .orElseThrow(() -> new IllegalStateException("Notification not found for DLQ: " + event.getId()));

        notification.setStatus(NotificationStatus.DLQ);
        notificationRepository.save(notification);

        meterRegistry.counter("notifications_dlq_total",
                "channel", notification.getChannel().name()
        ).increment();
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    @Transactional
    public void updateStatus(Notification notification, NotificationStatus newStatus) {
        notification.setStatus(newStatus);
        notificationRepository.save(notification);
    }

    private boolean isTerminal(NotificationStatus status) {
        return status == NotificationStatus.SENT
                || status == NotificationStatus.FAILED_PERMANENT
                || status == NotificationStatus.DLQ
                || status == NotificationStatus.CANCELLED;
    }
}
