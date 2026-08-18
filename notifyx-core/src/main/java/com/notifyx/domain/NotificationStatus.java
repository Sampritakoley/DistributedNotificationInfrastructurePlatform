package com.notifyx.domain;

public enum NotificationStatus {
    ACCEPTED,
    QUEUED,
    PROCESSING,
    SENT,
    FAILED_RETRYABLE,
    FAILED_PERMANENT,
    DLQ,
    CANCELLED
}
