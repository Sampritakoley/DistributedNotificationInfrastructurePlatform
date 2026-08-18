package com.notifyx.repository;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Optional<Notification> findByIdempotencyKey(String idempotencyKey);

    /**
     * Finds notifications ready to be dispatched to Kafka, ordered by priority then creation time.
     *
     * Uses a simple JPQL query sorting by the numeric `priorityOrder` field (1=HIGH, 2=MEDIUM, 3=LOW)
     * which avoids complex CASE expressions that are fragile across JPA providers.
     *
     * The `sendAt` filter handles scheduled notifications — null means "send immediately",
     * a future timestamp means the notification should not be dispatched yet.
     */
    @Query("""
            SELECT n FROM Notification n
            WHERE n.status = :status
              AND (n.sendAt IS NULL OR n.sendAt <= :now)
            ORDER BY n.priorityOrder ASC, n.createdAt ASC
            """)
    List<Notification> findPendingNotifications(
            @Param("status") NotificationStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );
}
