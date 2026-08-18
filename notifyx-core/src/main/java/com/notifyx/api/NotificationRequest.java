package com.notifyx.api;

import com.notifyx.domain.NotificationChannel;
import com.notifyx.domain.NotificationPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
public class NotificationRequest {

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;

    @NotBlank(message = "Recipient is required")
    private String recipient;

    @NotNull(message = "Channel is required")
    private NotificationChannel channel;

    private NotificationPriority priority = NotificationPriority.MEDIUM;

    private String templateId;

    private Map<String, Object> payload;
    
    private Instant sendAt;
}
