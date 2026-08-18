package com.notifyx.api;

import com.notifyx.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @PostMapping
    public ResponseEntity<NotificationResponse> submitNotification(@Valid @RequestBody NotificationRequest request) {
        NotificationResponse response = notificationService.submitNotification(request);
        return ResponseEntity.accepted().body(response);
    }
}
