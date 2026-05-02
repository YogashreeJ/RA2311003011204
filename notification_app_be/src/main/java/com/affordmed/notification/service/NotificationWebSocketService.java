package com.affordmed.notification.service;

import com.affordmed.logging.Logger;
import com.affordmed.notification.model.Notification;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Sends real-time notifications to connected students via WebSocket (STOMP).
 *
 * Students subscribe to: /user/{studentId}/queue/notifications
 * Server pushes to:      /user/{studentId}/queue/notifications
 *
 * This is the real-time mechanism referenced in Stage 1 REST API design.
 */
@Service
public class NotificationWebSocketService {

    private final SimpMessagingTemplate messagingTemplate;

    public NotificationWebSocketService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void sendToStudent(Long studentId, Notification notification) {
        try {
            String destination = "/queue/notifications";
            messagingTemplate.convertAndSendToUser(
                    studentId.toString(),
                    destination,
                    notification
            );
            Logger.Log("backend", "debug", "middleware",
                    "WebSocket push sent to studentId=" + studentId
                            + " notificationId=" + notification.getId());
        } catch (Exception e) {
            Logger.Log("backend", "warn", "middleware",
                    "Failed to push WebSocket event to studentId=" + studentId
                            + ": " + e.getMessage());
        }
    }
}
