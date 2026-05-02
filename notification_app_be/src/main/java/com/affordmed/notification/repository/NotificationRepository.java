package com.affordmed.notification.repository;

import com.affordmed.notification.model.Notification;
import com.affordmed.notification.model.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, String> {

    /**
     * Fetch unread notifications for a student, ordered newest first.
     * Uses composite index (studentId, isRead, createdAt DESC).
     *
     * Replaces the slow Stage-3 query:
     *   SELECT * FROM notifications WHERE studentID = ? AND isRead = false ORDER BY createdAt DESC
     *
     * The original was slow because there was no composite index on (studentId, isRead, createdAt).
     * With the index added, this query does an index-range scan instead of a full table scan.
     */
    @Query("SELECT n FROM Notification n WHERE n.studentId = :studentId AND n.isRead = false ORDER BY n.createdAt DESC")
    List<Notification> findUnreadByStudentIdOrderByCreatedAtDesc(@Param("studentId") Long studentId);

    /**
     * Get all notifications for a student (read + unread), newest first.
     */
    List<Notification> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    /**
     * Stage 3 optimised query — find all students who received a Placement
     * notification in the last 7 days. Uses type index.
     */
    @Query("SELECT DISTINCT n.studentId FROM Notification n " +
           "WHERE n.notificationType = :type AND n.createdAt >= :since")
    List<Long> findStudentIdsByTypeAndCreatedAtAfter(
            @Param("type") NotificationType type,
            @Param("since") LocalDateTime since);

    /**
     * Mark a single notification as read.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.id = :id AND n.studentId = :studentId")
    int markAsRead(@Param("id") String id, @Param("studentId") Long studentId);

    /**
     * Mark all notifications for a student as read.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.studentId = :studentId AND n.isRead = false")
    int markAllAsRead(@Param("studentId") Long studentId);

    /**
     * Count unread notifications for a student.
     */
    long countByStudentIdAndIsReadFalse(Long studentId);

    /**
     * Check if external ID already imported (idempotent sync).
     */
    boolean existsByExternalId(String externalId);

    /**
     * Priority inbox query — order by type weight (Placement > Result > Event)
     * and then by recency. Used for Stage 6 priority inbox.
     */
    @Query(value = """
            SELECT n FROM Notification n
            WHERE n.studentId = :studentId
            ORDER BY
                CASE n.notificationType
                    WHEN 'Placement' THEN 1
                    WHEN 'Result'    THEN 2
                    WHEN 'Event'     THEN 3
                    ELSE 4
                END ASC,
                n.createdAt DESC
            """)
    List<Notification> findPriorityOrderedByStudentId(@Param("studentId") Long studentId);
}
