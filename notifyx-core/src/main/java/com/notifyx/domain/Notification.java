package com.notifyx.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "idempotency_key", unique = true, nullable = false, updatable = false)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationPriority priority;

    /**
     * Numeric representation of priority for simple, fast ORDER BY in SQL.
     * HIGH=1, MEDIUM=2, LOW=3
     * Stored so we avoid a CASE expression in every query.
     */
    @Column(name = "priority_order", nullable = false)
    @Builder.Default
    private int priorityOrder = 2;

    @Column(nullable = false)
    private String recipient;

    @Column(name = "template_id")
    private String templateId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "send_at")
    private Instant sendAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "notification", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DeliveryAttempt> deliveryAttempts = new ArrayList<>();

    public void addDeliveryAttempt(DeliveryAttempt attempt) {
        deliveryAttempts.add(attempt);
        attempt.setNotification(this);
    }

    /**
     * Converts the NotificationPriority enum to its integer ordering value.
     */
    public static int toPriorityOrder(NotificationPriority priority) {
        return switch (priority) {
            case HIGH   -> 1;
            case MEDIUM -> 2;
            case LOW    -> 3;
        };
    }
}
