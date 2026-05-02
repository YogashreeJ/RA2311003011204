package com.affordmed.notification.dto;

import java.util.List;

public class PriorityInboxResponse {

    private Long studentId;
    private int topN;
    private List<NotificationDTO> notifications;

    public PriorityInboxResponse(Long studentId, int topN, List<NotificationDTO> notifications) {
        this.studentId = studentId;
        this.topN = topN;
        this.notifications = notifications;
    }

    public Long getStudentId()                    { return studentId; }
    public int getTopN()                          { return topN; }
    public List<NotificationDTO> getNotifications() { return notifications; }
}
