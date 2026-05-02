package com.affordmed.notification.dto;

import com.affordmed.notification.model.Notification;
import com.affordmed.notification.model.NotificationType;

import java.time.LocalDateTime;

public class NotificationDTO {

    private String id;
    private Long studentId;
    private NotificationType notificationType;
    private String message;
    private boolean isRead;
    private LocalDateTime createdAt;
    private double priorityScore;

    public NotificationDTO() {}

    public static NotificationDTO from(Notification n) {
        NotificationDTO dto = new NotificationDTO();
        dto.id = n.getId();
        dto.studentId = n.getStudentId();
        dto.notificationType = n.getNotificationType();
        dto.message = n.getMessage();
        dto.isRead = n.isRead();
        dto.createdAt = n.getCreatedAt();
        return dto;
    }

    public String getId()                        { return id; }
    public Long getStudentId()                   { return studentId; }
    public NotificationType getNotificationType() { return notificationType; }
    public String getMessage()                   { return message; }
    public boolean isRead()                      { return isRead; }
    public LocalDateTime getCreatedAt()          { return createdAt; }
    public double getPriorityScore()             { return priorityScore; }

    public void setPriorityScore(double priorityScore) { this.priorityScore = priorityScore; }
}
