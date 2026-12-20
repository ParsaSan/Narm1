package ir.pgu.erp.parser;

import java.util.List;

public record ScheduleRow(
        String term,
        String courseName,
        String groupNo,
        String offeringCode,     // کدمشخصه: شماره‌ی گروه-کلاس، نه کد درس
        String instructorName,
        String deliveryMode,     // حضوری / مجازی / null
        String scheduleText) {   // متن خام نرمال‌شده؛ ممکن است خالی باشد

    public List<ScheduleSession> sessions() {
        return ScheduleSession.parse(scheduleText);
    }
}