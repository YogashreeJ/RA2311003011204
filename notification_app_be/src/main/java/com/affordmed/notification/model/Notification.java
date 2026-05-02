package com.affordmed.notification.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Notification entity persisted in the notifications table.
 *
 * DB Schema (PostgreSQL):
 * ─────────────────────────────────────────────────────
 * CREATE TABLE notifications (
 *     id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 *     student_id      BIGINT NOT NULL,
 *     type            VARCHAR(20) NOT NULL CHECK (type IN ('Event','Result','Placement')),
 *     message         TEXT NOT NULL,
 *     is_read         BOOLEAN NOT NULL DEFAULT FALSE,
 *     created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 *     external_id     VARCHAR(100) UNIQUE  -- ID from the evaluation service
 * );
 *
 * -- Indexes for query performance (Stage 3):
 * CREATE INDEX idx_notifications_student_unread
 *     ON notifications (student_id, is_read, created_at DESC);
 * CREATE INDEX idx_notifications_type
 *     ON notifications (type);
 * CREATE INDEX idx_notifications_created_at
 *     ON notifications (created_at DESC);
 */
@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notifications_student_unread",
                columnList = "studentId, isRead, createdAt DESC"),
        @Index(name = "idx_notifications_type",
                columnList = "notificationType"),
        @Index(name = "idx_notifications_created_at",
                columnList = "createdAt DESC")
})
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType notificationType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    private boolean isRead = false;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(unique = true)
    private String externalId;  // ID from the evaluation service API

    // ── Constructors ──────────────────────────────────────────────────────────
    public Notification() {}

    public Notification(Long studentId, NotificationType notificationType,
                        String message, String externalId) {
        this.studentId = studentId;
        this.notificationType = notificationType;
        this.message = message;
        this.externalId = externalId;
        this.createdAt = LocalDateTime.now();
    }

    // ── Getters & Setters ─────────────────────────────────────────────────────
    public String getId()                        { return id; }
    public Long getStudentId()                   { return studentId; }
    public NotificationType getNotificationType() { return notificationType; }
    public String getMessage()                   { return message; }
    public boolean isRead()                      { return isRead; }
    public LocalDateTime getCreatedAt()          { return createdAt; }
    public String getExternalId()                { return externalId; }

    public void setId(String id)                                   { this.id = id; }
    public void setStudentId(Long studentId)                       { this.studentId = studentId; }
    public void setNotificationType(NotificationType type)          { this.notificationType = type; }
    public void setMessage(String message)                         { this.message = message; }
    public void setRead(boolean read)                              { this.isRead = read; }
    public void setCreatedAt(LocalDateTime createdAt)              { this.createdAt = createdAt; }
    public void setExternalId(String externalId)                   { this.externalId = externalId; }
}
