package ir.pgu.notification.dto;

public record ReminderSettingRequest(
        boolean oneDayBefore,
        boolean oneHourBefore
) {
}