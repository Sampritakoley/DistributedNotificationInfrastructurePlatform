package com.notifyx.service;

import com.notifyx.api.NotificationRequest;
import com.notifyx.api.NotificationResponse;
import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationChannel;
import com.notifyx.domain.NotificationStatus;
import com.notifyx.idempotency.IdempotencyService;
import com.notifyx.ratelimit.RateLimiterService;
import com.notifyx.repository.NotificationRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private RateLimiterService rateLimiterService;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(
                notificationRepository,
                idempotencyService,
                rateLimiterService,
                new SimpleMeterRegistry()
        );
    }

    @Test
    void submitNotification_Success() {
        NotificationRequest request = new NotificationRequest();
        request.setIdempotencyKey("test-key-1");
        request.setChannel(NotificationChannel.EMAIL);
        request.setRecipient("test@example.com");

        when(rateLimiterService.isAllowed("EMAIL")).thenReturn(true);
        when(idempotencyService.checkAndLock("test-key-1")).thenReturn(true);
        when(notificationRepository.findByIdempotencyKey("test-key-1")).thenReturn(Optional.empty());

        Notification savedMock = Notification.builder()
                .id(UUID.randomUUID())
                .status(NotificationStatus.ACCEPTED)
                .build();
        when(notificationRepository.saveAndFlush(any(Notification.class))).thenReturn(savedMock);

        NotificationResponse response = notificationService.submitNotification(request);

        assertNotNull(response.getNotificationId());
        assertEquals(NotificationStatus.ACCEPTED, response.getStatus());
        
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).saveAndFlush(captor.capture());
        assertEquals("test-key-1", captor.getValue().getIdempotencyKey());
    }

    @Test
    void submitNotification_RateLimitExceeded() {
        NotificationRequest request = new NotificationRequest();
        request.setIdempotencyKey("test-key-2");
        request.setChannel(NotificationChannel.SMS);

        when(rateLimiterService.isAllowed("SMS")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> {
            notificationService.submitNotification(request);
        });

        verifyNoInteractions(idempotencyService, notificationRepository);
    }
}
