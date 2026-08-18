package com.notifyx.provider;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class MockSmsProvider implements NotificationProvider {

    @Override
    public boolean send(Notification notification) {
        log.info("[MOCK SMS] Sending SMS to {}", notification.getRecipient());
        try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return true;
    }

    @Override
    public NotificationChannel getSupportedChannel() {
        return NotificationChannel.SMS;
    }

    @Override
    public String getProviderName() {
        return "MOCK_SMS_PROVIDER_1";
    }
}
