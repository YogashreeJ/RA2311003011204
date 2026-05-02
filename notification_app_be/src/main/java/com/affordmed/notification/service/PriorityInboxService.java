package com.affordmed.notification.service;

import com.affordmed.logging.Logger;
import com.affordmed.notification.dto.NotificationDTO;
import com.affordmed.notification.dto.PriorityInboxResponse;
import com.affordmed.notification.model.Notification;
import com.affordmed.notification.model.NotificationType;
import com.affordmed.notification.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Priority Inbox Service (Stage 6)
 *
 * Priority score = typeWeight + recencyScore
 *
 * Type weights (Placement > Result > Event):
 *   Placement → 300
 *   Result    → 200
 *   Event     → 100
 *
 * Recency score: decays over time.
 *   recencyScore = 100 * e^(-hoursOld / 72)
 *   — A notification 0 hours old scores 100.
 *   — A notification 72 hours old scores ~37.
 *   — A notification 1 week old scores ~7.
 *
 * Final score ranges roughly 100–400.
 * The top-N notifications by this score form the priority inbox.
 *
 * Maintaining top-N efficiently as new notifications arrive:
 * Use a min-heap (PriorityQueue) of size N. For each new notification,
 * compute its score. If score > heap.peek(), poll and add. O(log N) per insert.
 */
@Service
public class PriorityInboxService {

    private static final double TYPE_WEIGHT_PLACEMENT = 300.0;
    private static final double TYPE_WEIGHT_RESULT    = 200.0;
    private static final double TYPE_WEIGHT_EVENT     = 100.0;
    private static final double RECENCY_DECAY_HOURS   = 72.0;

    @Value("${notification.priority.default-top-n:10}")
    private int defaultTopN;

    private final NotificationRepository notificationRepository;

    public PriorityInboxService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Returns top-N prioritised notifications for a student.
     *
     * @param studentId the student
     * @param topN      number of results (null → use configured default)
     */
    public PriorityInboxResponse getPriorityInbox(Long studentId, Integer topN) {
        int n = (topN != null && topN > 0) ? topN : defaultTopN;

        Logger.Log("backend", "info", "service",
                "Computing priority inbox for studentId=" + studentId + " topN=" + n);

        List<Notification> all = notificationRepository.findByStudentIdOrderByCreatedAtDesc(studentId);

        if (all.isEmpty()) {
            Logger.Log("backend", "info", "service",
                    "No notifications found for studentId=" + studentId);
            return new PriorityInboxResponse(studentId, n, List.of());
        }

        LocalDateTime now = LocalDateTime.now();

        List<NotificationDTO> prioritised = all.stream()
                .map(notification -> {
                    NotificationDTO dto = NotificationDTO.from(notification);
                    dto.setPriorityScore(computePriorityScore(notification, now));
                    return dto;
                })
                .sorted(Comparator.comparingDouble(NotificationDTO::getPriorityScore).reversed())
                .limit(n)
                .collect(Collectors.toList());

        Logger.Log("backend", "info", "service",
                "Priority inbox computed for studentId=" + studentId
                        + ": returning " + prioritised.size() + " notifications out of " + all.size());

        return new PriorityInboxResponse(studentId, n, prioritised);
    }

    /**
     * Compute the composite priority score for a notification.
     */
    public double computePriorityScore(Notification n, LocalDateTime now) {
        double typeWeight = switch (n.getNotificationType()) {
            case Placement -> TYPE_WEIGHT_PLACEMENT;
            case Result    -> TYPE_WEIGHT_RESULT;
            case Event     -> TYPE_WEIGHT_EVENT;
        };

        long hoursOld = ChronoUnit.HOURS.between(n.getCreatedAt(), now);
        hoursOld = Math.max(0, hoursOld); // guard against future timestamps
        double recencyScore = 100.0 * Math.exp(-hoursOld / RECENCY_DECAY_HOURS);

        return typeWeight + recencyScore;
    }
}
