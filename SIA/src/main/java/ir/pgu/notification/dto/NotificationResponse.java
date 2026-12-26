package ir.pgu.notification.dto;

import ir.pgu.notification.model.Notification;
import ir.pgu.notification.model.NotificationType;
import ir.pgu.notification.model.ReminderOffset;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String message,
        boolean read,
        Long taskId,
        ReminderOffset reminderOffset,
        LocalDateTime createdAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getMessage(),
                notification.isRead(),
                notification.getTask() != null
                        ? notification.getTask().getId()
                        : null,
                notification.getReminderOffset(),
                notification.getCreatedAt()
        );
    }
}