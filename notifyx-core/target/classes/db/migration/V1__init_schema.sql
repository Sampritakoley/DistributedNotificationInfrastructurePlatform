-- V1__init_schema.sql

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    channel VARCHAR(50) NOT NULL,
    priority VARCHAR(50) NOT NULL,
    priority_order INT NOT NULL DEFAULT 2,
    recipient VARCHAR(255) NOT NULL,
    template_id VARCHAR(255),
    payload JSONB,
    status VARCHAR(50) NOT NULL,
    retry_count INT NOT NULL DEFAULT 0,
    send_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL
);

-- Queries filter heavily on status; also composite for outbox poller
CREATE INDEX idx_notifications_status ON notifications(status);
CREATE INDEX idx_notifications_idempotency_key ON notifications(idempotency_key);
CREATE INDEX idx_notifications_outbox ON notifications(status, priority_order, created_at);

CREATE TABLE delivery_attempts (
    id UUID PRIMARY KEY,
    notification_id UUID NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    provider_name VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL,
    error_message VARCHAR(1000),
    attempt_number INT NOT NULL,
    provider_response_id VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_delivery_attempts_notification_id ON delivery_attempts(notification_id);

CREATE TABLE notification_templates (
    template_id VARCHAR(255) PRIMARY KEY,
    channel VARCHAR(50) NOT NULL,
    subject_template VARCHAR(500),
    body_template TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE
);
