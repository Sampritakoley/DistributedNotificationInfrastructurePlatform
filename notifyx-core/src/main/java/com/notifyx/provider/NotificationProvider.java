package com.notifyx.provider;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationChannel;

public interface NotificationProvider {
    
    /**
     * @return true if the notification was sent successfully, false otherwise.
     * Throws an exception for transient failures (e.g., timeout).
     */
    boolean send(Notification notification);

    NotificationChannel getSupportedChannel();
    
    String getProviderName();
}
