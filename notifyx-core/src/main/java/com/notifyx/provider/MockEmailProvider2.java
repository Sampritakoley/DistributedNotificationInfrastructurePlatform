package com.notifyx.provider;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Order(2) // Lower priority than MockEmailProvider
public class MockEmailProvider2 implements NotificationProvider {

    @Override
    public boolean send(Notification notification) {
        log.info("[MOCK EMAIL 2 - FALLBACK] Sending email to {}", notification.getRecipient());
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return true;
    }

    @Override
    public NotificationChannel getSupportedChannel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public String getProviderName() {
        return "MOCK_EMAIL_PROVIDER_2";
    }
}
