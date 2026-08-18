package com.notifyx.messaging;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationStatus;
import com.notifyx.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPoller {

    private final NotificationRepository notificationRepository;
    private final NotificationEventPublisher eventPublisher;

    /**
     * Polls for ACCEPTED notifications every 2 seconds and publishes them to Kafka.
     * Notifications are fetched in priority order (HIGH → MEDIUM → LOW) and then by
     * creation time (FIFO within the same priority band).
     *
     * The sendAt filter ensures scheduled notifications are not dispatched early.
     */
    @Scheduled(fixedDelayString = "${notifyx.outbox.poll.interval:2000}")
    public void pollAndPublish() {
        List<Notification> pending = notificationRepository.findPendingNotifications(
                NotificationStatus.ACCEPTED,
                Instant.now(),
                PageRequest.of(0, 100)
        );

        if (!pending.isEmpty()) {
            log.info("Outbox poller found {} pending notifications", pending.size());
        }

        for (Notification notification : pending) {
            try {
                // Mark QUEUED first so another pod doesn't pick this up on the next poll
                notification.setStatus(NotificationStatus.QUEUED);
                notificationRepository.save(notification);

                // Then publish to Kafka (non-blocking; failures are logged by the publisher)
                eventPublisher.publish(notification);

            } catch (Exception e) {
                log.error("Failed to process outbox notification {}", notification.getId(), e);
                // Status stays QUEUED or ACCEPTED; next poll will not re-pick QUEUED records.
                // A separate recovery job can reset QUEUED → ACCEPTED on restart if needed.
            }
        }
    }
}
