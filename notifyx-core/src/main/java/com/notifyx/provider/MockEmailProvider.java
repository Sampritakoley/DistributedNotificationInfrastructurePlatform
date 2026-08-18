package com.notifyx.provider;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Order(1)
public class MockEmailProvider implements NotificationProvider {

    @Override
    public boolean send(Notification notification) {
        log.info("[MOCK EMAIL] Sending email to {}", notification.getRecipient());
        // Simulate network delay
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return true;
    }

    @Override
    public NotificationChannel getSupportedChannel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public String getProviderName() {
        return "MOCK_EMAIL_PROVIDER_1";
    }
}
