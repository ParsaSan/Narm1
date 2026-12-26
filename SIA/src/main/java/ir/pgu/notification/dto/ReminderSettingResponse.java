package ir.pgu.notification.dto;

import ir.pgu.notification.model.ReminderSetting;

import java.time.LocalDateTime;

public record ReminderSettingResponse(
        boolean oneDayBefore,
        boolean oneHourBefore,
        LocalDateTime updatedAt
) {
    public static ReminderSettingResponse from(ReminderSetting setting) {
        return new ReminderSettingResponse(
                setting.isOneDayBefore(),
                setting.isOneHourBefore(),
                setting.getUpdatedAt()
        );
    }
}