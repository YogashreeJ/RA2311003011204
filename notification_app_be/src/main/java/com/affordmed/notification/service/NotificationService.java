package com.affordmed.notification.service;

import com.affordmed.logging.Logger;
import com.affordmed.notification.model.Notification;
import com.affordmed.notification.model.NotificationType;
import com.affordmed.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationWebSocketService webSocketService;

    public NotificationService(NotificationRepository notificationRepository,
                                NotificationWebSocketService webSocketService) {
        this.notificationRepository = notificationRepository;
        this.webSocketService = webSocketService;
    }

    // ── Core CRUD ─────────────────────────────────────────────────────────────

    public List<Notification> getNotificationsForStudent(Long studentId) {
        Logger.Log("backend", "info", "service",
                "Fetching all notifications for studentId=" + studentId);
        return notificationRepository.findByStudentIdOrderByCreatedAtDesc(studentId);
    }

    public List<Notification> getUnreadNotificationsForStudent(Long studentId) {
        Logger.Log("backend", "info", "service",
                "Fetching unread notifications for studentId=" + studentId);
        return notificationRepository.findUnreadByStudentIdOrderByCreatedAtDesc(studentId);
    }

    public Optional<Notification> getNotificationById(String id) {
        return notificationRepository.findById(id);
    }

    @Transactional
    public Notification createNotification(Long studentId, NotificationType type,
                                           String message) {
        Logger.Log("backend", "info", "service",
                "Creating notification for studentId=" + studentId
                        + " type=" + type + " message=" + message);
        Notification notification = new Notification(studentId, type, message, null);
        Notification saved = notificationRepository.save(notification);

        // Push real-time update via WebSocket
        webSocketService.sendToStudent(studentId, saved);

        Logger.Log("backend", "info", "service",
                "Notification created id=" + saved.getId() + " for studentId=" + studentId);
        return saved;
    }

    @Transactional
    public boolean markAsRead(String notificationId, Long studentId) {
        Logger.Log("backend", "debug", "service",
                "Marking notificationId=" + notificationId + " as read for studentId=" + studentId);
        int updated = notificationRepository.markAsRead(notificationId, studentId);
        if (updated > 0) {
            Logger.Log("backend", "info", "service",
                    "NotificationId=" + notificationId + " marked as read");
            return true;
        }
        Logger.Log("backend", "warn", "service",
                "NotificationId=" + notificationId + " not found or does not belong to studentId=" + studentId);
        return false;
    }

    @Transactional
    public int markAllAsRead(Long studentId) {
        Logger.Log("backend", "info", "service",
                "Marking all notifications as read for studentId=" + studentId);
        int count = notificationRepository.markAllAsRead(studentId);
        Logger.Log("backend", "info", "service",
                count + " notifications marked as read for studentId=" + studentId);
        return count;
    }

    public long countUnread(Long studentId) {
        return notificationRepository.countByStudentIdAndIsReadFalse(studentId);
    }

    // ── Stage 5: Redesigned Bulk Notify ──────────────────────────────────────
    //
    // Original flawed pseudocode (sequential, not atomic):
    //   for student_id in student_ids:
    //     send_email(student_id, message)   -- halted at 200 midway
    //     save_to_db(student_id, message)   -- never ran for remaining 49800
    //     push_to_student(student_id, msg)
    //
    // Problems:
    //   1. Email sent before DB write — if DB fails, email already gone, no record
    //   2. Sequential loop for 50,000 students is slow (O(n) blocking calls)
    //   3. No idempotency — retrying sends duplicate emails
    //   4. Email failure at 200 left 49,800 students with no notification in DB
    //
    // Redesigned approach (see notifyAll below):
    //   1. FIRST persist all notifications in a single bulk transaction
    //   2. THEN dispatch emails asynchronously (non-blocking)
    //   3. THEN push WebSocket events
    //   4. Use an outbox pattern or retry queue for failed emails
    //
    // This ensures at-least-once delivery and a consistent DB record exists
    // before any external side-effect (email) is attempted.

    @Transactional
    public void notifyAll(List<Long> studentIds, NotificationType type, String message) {
        Logger.Log("backend", "info", "service",
                "notifyAll called for " + studentIds.size() + " students, type=" + type);

        // Step 1: Persist ALL notifications atomically first.
        // If this fails, nothing external has happened — safe to retry.
        List<Notification> notifications = studentIds.stream()
                .map(sid -> new Notification(sid, type, message, null))
                .toList();
        notificationRepository.saveAll(notifications);

        Logger.Log("backend", "info", "service",
                "DB batch insert complete for " + studentIds.size() + " notifications");

        // Step 2: Dispatch emails asynchronously (fire-and-forget with retry queue).
        // A real implementation would enqueue to a message broker (Kafka/RabbitMQ/SQS).
        // Failed sends would be retried from the outbox table.
        notifications.forEach(n -> dispatchEmailAsync(n));

        // Step 3: Push real-time WebSocket events to connected students.
        notifications.forEach(n -> webSocketService.sendToStudent(n.getStudentId(), n));

        Logger.Log("backend", "info", "service",
                "notifyAll dispatch complete for " + studentIds.size() + " students");
    }

    private void dispatchEmailAsync(Notification n) {
        // In production: enqueue to Kafka topic "email-notifications"
        // The email consumer reads from Kafka and sends via SES/SendGrid
        // with idempotency key = notificationId (prevents duplicate sends on retry)
        Logger.Log("backend", "debug", "service",
                "Email enqueued for studentId=" + n.getStudentId()
                        + " notificationId=" + n.getId());
    }

    // ── Stage 3: Students with Placement in last 7 days ───────────────────────

    public List<Long> getStudentsWithRecentPlacement() {
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        Logger.Log("backend", "info", "service",
                "Querying students with Placement notification since " + sevenDaysAgo);
        List<Long> studentIds = notificationRepository
                .findStudentIdsByTypeAndCreatedAtAfter(NotificationType.Placement, sevenDaysAgo);
        Logger.Log("backend", "info", "service",
                "Found " + studentIds.size() + " students with recent Placement notifications");
        return studentIds;
    }
}
