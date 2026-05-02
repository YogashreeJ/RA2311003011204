package com.affordmed.notification.service;

import com.affordmed.logging.Logger;
import com.affordmed.notification.dto.EvalNotification;
import com.affordmed.notification.model.Notification;
import com.affordmed.notification.model.NotificationType;
import com.affordmed.notification.repository.NotificationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Syncs notifications from the evaluation service API into the local DB.
 * Idempotent: skips notifications already imported by externalId.
 */
@Service
public class NotificationSyncService {

    @Value("${eval.service.base-url}")
    private String baseUrl;

    @Value("${eval.service.auth-token}")
    private String authToken;

    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // Default student ID to attribute synced notifications to (demo)
    private static final Long DEFAULT_STUDENT_ID = 1042L;

    public NotificationSyncService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Fetch notifications from the eval API and store new ones in DB.
     * Returns the list of newly imported notifications.
     */
    public List<Notification> syncNotifications() {
        Logger.Log("backend", "info", "service",
                "Starting notification sync from evaluation API");

        List<EvalNotification> evalNotifications = fetchFromEvalApi();
        List<Notification> imported = new ArrayList<>();

        for (EvalNotification en : evalNotifications) {
            if (notificationRepository.existsByExternalId(en.getId())) {
                Logger.Log("backend", "debug", "service",
                        "Notification already imported, skipping externalId=" + en.getId());
                continue;
            }

            NotificationType type;
            try {
                type = NotificationType.valueOf(en.getType());
            } catch (IllegalArgumentException e) {
                Logger.Log("backend", "warn", "service",
                        "Unknown notification type '" + en.getType()
                                + "' for externalId=" + en.getId() + ", skipping");
                continue;
            }

            Notification notification = new Notification(
                    DEFAULT_STUDENT_ID, type, en.getMessage(), en.getId());

            // Parse timestamp from eval API
            if (en.getTimestamp() != null) {
                try {
                    LocalDateTime ts = LocalDateTime.parse(en.getTimestamp(),
                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                    notification.setCreatedAt(ts);
                } catch (Exception e) {
                    Logger.Log("backend", "warn", "service",
                            "Could not parse timestamp '" + en.getTimestamp()
                                    + "', using current time");
                }
            }

            notificationRepository.save(notification);
            imported.add(notification);
            Logger.Log("backend", "info", "service",
                    "Imported notification externalId=" + en.getId()
                            + " type=" + type + " studentId=" + DEFAULT_STUDENT_ID);
        }

        Logger.Log("backend", "info", "service",
                "Sync complete. Imported " + imported.size()
                        + " new notifications out of " + evalNotifications.size() + " fetched");
        return imported;
    }

    private List<EvalNotification> fetchFromEvalApi() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/notifications"))
                    .header("Authorization", authToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode notificationsNode = root.get("notifications");
                List<EvalNotification> list = new ArrayList<>();
                if (notificationsNode != null && notificationsNode.isArray()) {
                    for (JsonNode node : notificationsNode) {
                        list.add(objectMapper.treeToValue(node, EvalNotification.class));
                    }
                }
                Logger.Log("backend", "info", "service",
                        "Fetched " + list.size() + " notifications from eval API");
                return list;
            } else {
                Logger.Log("backend", "error", "service",
                        "Eval API returned HTTP " + response.statusCode()
                                + " when fetching notifications");
                return List.of();
            }
        } catch (Exception e) {
            Logger.Log("backend", "fatal", "service",
                    "Exception fetching notifications from eval API: " + e.getMessage());
            return List.of();
        }
    }
}
