package com.affordmed.notification.controller;

import com.affordmed.logging.Logger;
import com.affordmed.notification.dto.NotificationDTO;
import com.affordmed.notification.dto.PriorityInboxResponse;
import com.affordmed.notification.model.Notification;
import com.affordmed.notification.model.NotificationType;
import com.affordmed.notification.service.NotificationService;
import com.affordmed.notification.service.NotificationSyncService;
import com.affordmed.notification.service.PriorityInboxService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * REST API for the Campus Notification Platform.
 *
 * Stage 1 endpoints (as designed in notification_system_design.md):
 *
 *   GET  /api/v1/students/{studentId}/notifications              — all notifications
 *   GET  /api/v1/students/{studentId}/notifications/unread       — unread only
 *   GET  /api/v1/students/{studentId}/notifications/{id}         — single notification
 *   POST /api/v1/students/{studentId}/notifications              — create
 *   PUT  /api/v1/students/{studentId}/notifications/{id}/read    — mark as read
 *   PUT  /api/v1/students/{studentId}/notifications/read-all     — mark all as read
 *   GET  /api/v1/students/{studentId}/notifications/unread-count — unread count
 *   GET  /api/v1/students/{studentId}/notifications/priority     — priority inbox (Stage 6)
 *   POST /api/v1/notifications/notify-all                        — bulk notify (Stage 5)
 *   POST /api/v1/notifications/sync                              — sync from eval API
 *   GET  /api/v1/notifications/placement-students                — Stage 3 query
 */
@RestController
@RequestMapping("/api/v1")
public class NotificationController {

    private final NotificationService notificationService;
    private final PriorityInboxService priorityInboxService;
    private final NotificationSyncService notificationSyncService;

    public NotificationController(NotificationService notificationService,
                                   PriorityInboxService priorityInboxService,
                                   NotificationSyncService notificationSyncService) {
        this.notificationService = notificationService;
        this.priorityInboxService = priorityInboxService;
        this.notificationSyncService = notificationSyncService;
    }

    // ── GET all notifications for a student ───────────────────────────────────

    @GetMapping("/students/{studentId}/notifications")
    public ResponseEntity<List<NotificationDTO>> getAllNotifications(
            @PathVariable Long studentId) {
        Logger.Log("backend", "info", "controller",
                "GET /students/" + studentId + "/notifications");
        List<NotificationDTO> dtos = notificationService.getNotificationsForStudent(studentId)
                .stream().map(NotificationDTO::from).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    // ── GET unread notifications ──────────────────────────────────────────────

    @GetMapping("/students/{studentId}/notifications/unread")
    public ResponseEntity<List<NotificationDTO>> getUnreadNotifications(
            @PathVariable Long studentId) {
        Logger.Log("backend", "info", "controller",
                "GET /students/" + studentId + "/notifications/unread");
        List<NotificationDTO> dtos = notificationService.getUnreadNotificationsForStudent(studentId)
                .stream().map(NotificationDTO::from).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    // ── GET unread count ──────────────────────────────────────────────────────

    @GetMapping("/students/{studentId}/notifications/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(@PathVariable Long studentId) {
        Logger.Log("backend", "debug", "controller",
                "GET /students/" + studentId + "/notifications/unread-count");
        long count = notificationService.countUnread(studentId);
        return ResponseEntity.ok(Map.of("studentId", studentId, "unreadCount", count));
    }

    // ── GET single notification ───────────────────────────────────────────────

    @GetMapping("/students/{studentId}/notifications/{id}")
    public ResponseEntity<NotificationDTO> getNotification(
            @PathVariable Long studentId, @PathVariable String id) {
        Logger.Log("backend", "debug", "controller",
                "GET /students/" + studentId + "/notifications/" + id);
        return notificationService.getNotificationById(id)
                .filter(n -> n.getStudentId().equals(studentId))
                .map(n -> ResponseEntity.ok(NotificationDTO.from(n)))
                .orElseGet(() -> {
                    Logger.Log("backend", "warn", "controller",
                            "Notification not found id=" + id + " studentId=" + studentId);
                    return ResponseEntity.notFound().build();
                });
    }

    // ── POST create notification ──────────────────────────────────────────────

    @PostMapping("/students/{studentId}/notifications")
    public ResponseEntity<NotificationDTO> createNotification(
            @PathVariable Long studentId,
            @RequestBody Map<String, String> body) {
        Logger.Log("backend", "info", "controller",
                "POST /students/" + studentId + "/notifications");
        try {
            NotificationType type = NotificationType.valueOf(body.get("type"));
            String message = body.get("message");
            if (message == null || message.isBlank()) {
                Logger.Log("backend", "warn", "controller",
                        "Create notification rejected: missing message field");
                return ResponseEntity.badRequest().build();
            }
            Notification created = notificationService.createNotification(studentId, type, message);
            return ResponseEntity.status(201).body(NotificationDTO.from(created));
        } catch (IllegalArgumentException e) {
            Logger.Log("backend", "warn", "controller",
                    "Create notification rejected: invalid type value");
            return ResponseEntity.badRequest().build();
        }
    }

    // ── PUT mark as read ──────────────────────────────────────────────────────

    @PutMapping("/students/{studentId}/notifications/{id}/read")
    public ResponseEntity<Map<String, Object>> markAsRead(
            @PathVariable Long studentId, @PathVariable String id) {
        Logger.Log("backend", "info", "controller",
                "PUT /students/" + studentId + "/notifications/" + id + "/read");
        boolean success = notificationService.markAsRead(id, studentId);
        if (success) return ResponseEntity.ok(Map.of("success", true));
        return ResponseEntity.notFound().build();
    }

    // ── PUT mark all as read ──────────────────────────────────────────────────

    @PutMapping("/students/{studentId}/notifications/read-all")
    public ResponseEntity<Map<String, Object>> markAllAsRead(@PathVariable Long studentId) {
        Logger.Log("backend", "info", "controller",
                "PUT /students/" + studentId + "/notifications/read-all");
        int count = notificationService.markAllAsRead(studentId);
        return ResponseEntity.ok(Map.of("markedAsRead", count));
    }

    // ── GET priority inbox (Stage 6) ──────────────────────────────────────────

    @GetMapping("/students/{studentId}/notifications/priority")
    public ResponseEntity<PriorityInboxResponse> getPriorityInbox(
            @PathVariable Long studentId,
            @RequestParam(required = false) Integer topN) {
        Logger.Log("backend", "info", "controller",
                "GET /students/" + studentId + "/notifications/priority topN=" + topN);
        PriorityInboxResponse response = priorityInboxService.getPriorityInbox(studentId, topN);
        return ResponseEntity.ok(response);
    }

    // ── POST bulk notify-all (Stage 5) ────────────────────────────────────────

    @PostMapping("/notifications/notify-all")
    public ResponseEntity<Map<String, Object>> notifyAll(@RequestBody Map<String, Object> body) {
        Logger.Log("backend", "info", "controller", "POST /notifications/notify-all");
        try {
            @SuppressWarnings("unchecked")
            List<Long> studentIds = ((List<Integer>) body.get("studentIds"))
                    .stream().map(Integer::longValue).toList();
            NotificationType type = NotificationType.valueOf((String) body.get("type"));
            String message = (String) body.get("message");
            notificationService.notifyAll(studentIds, type, message);
            Logger.Log("backend", "info", "controller",
                    "notify-all triggered for " + studentIds.size() + " students");
            return ResponseEntity.ok(Map.of(
                    "dispatched", studentIds.size(),
                    "message", "Notifications persisted and dispatch queued"
            ));
        } catch (Exception e) {
            Logger.Log("backend", "error", "controller",
                    "notify-all failed: " + e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST sync from eval API ───────────────────────────────────────────────

    @PostMapping("/notifications/sync")
    public ResponseEntity<Map<String, Object>> sync() {
        Logger.Log("backend", "info", "controller",
                "POST /notifications/sync — syncing from evaluation API");
        List<Notification> imported = notificationSyncService.syncNotifications();
        return ResponseEntity.ok(Map.of("imported", imported.size()));
    }

    // ── GET students with Placement in last 7 days (Stage 3) ──────────────────

    @GetMapping("/notifications/placement-students")
    public ResponseEntity<Map<String, Object>> getPlacementStudents() {
        Logger.Log("backend", "info", "controller",
                "GET /notifications/placement-students");
        List<Long> studentIds = notificationService.getStudentsWithRecentPlacement();
        return ResponseEntity.ok(Map.of(
                "count", studentIds.size(),
                "studentIds", studentIds
        ));
    }
}
