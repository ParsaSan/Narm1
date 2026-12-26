package ir.pgu.notification.service;

import ir.pgu.notification.dto.NotificationResponse;
import ir.pgu.notification.dto.ReminderSettingRequest;
import ir.pgu.notification.dto.ReminderSettingResponse;
import ir.pgu.notification.model.Notification;
import ir.pgu.notification.model.NotificationType;
import ir.pgu.notification.model.ReminderOffset;
import ir.pgu.notification.model.ReminderSetting;
import ir.pgu.notification.repository.NotificationRepository;
import ir.pgu.notification.repository.ReminderSettingRepository;
import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.user.model.User;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ReminderSettingRepository reminderSettingRepository;

    // دریافت تمام اعلان‌های کاربر
    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotifications(User user) {
        return notificationRepository
                .findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    // تعداد اعلان‌های خوانده‌نشده
    @Transactional(readOnly = true)
    public long getUnreadCount(User user) {
        return notificationRepository.countByUserAndReadFalse(user);
    }

    // خوانده‌شده کردن یک اعلان
    @Transactional
    public void markAsRead(Long notificationId, User user) {

        Notification notification = notificationRepository
                .findByIdAndUser(notificationId, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "اعلان موردنظر پیدا نشد."
                ));

        notification.setRead(true);

        notificationRepository.save(notification);
    }

    // خوانده‌شده کردن تمام اعلان‌ها
    @Transactional
    public void markAllAsRead(User user) {

        List<Notification> notifications =
                notificationRepository.findByUserOrderByCreatedAtDesc(user);

        notifications.forEach(notification -> notification.setRead(true));

        notificationRepository.saveAll(notifications);
    }

    // دریافت تنظیمات یادآوری
    @Transactional
    public ReminderSettingResponse getSettings(User user) {

        ReminderSetting setting = reminderSettingRepository
                .findByUser(user)
                .orElseGet(() -> reminderSettingRepository.save(
                        ReminderSetting.builder()
                                .user(user)
                                .oneDayBefore(true)
                                .oneHourBefore(true)
                                .build()
                ));

        return ReminderSettingResponse.from(setting);
    }

    // تغییر تنظیمات یادآوری
    @Transactional
    public ReminderSettingResponse updateSettings(
            User user,
            ReminderSettingRequest request
    ) {

        ReminderSetting setting = reminderSettingRepository
                .findByUser(user)
                .orElseGet(() -> ReminderSetting.builder()
                        .user(user)
                        .build());

        setting.setOneDayBefore(request.oneDayBefore());
        setting.setOneHourBefore(request.oneHourBefore());

        ReminderSetting savedSetting =
                reminderSettingRepository.save(setting);

        return ReminderSettingResponse.from(savedSetting);
    }

    // ایجاد اعلان پایان همگام‌سازی LMS
    @Transactional
    public void createLmsSyncNotification(User user) {

        Notification notification = Notification.builder()
                .user(user)
                .type(NotificationType.LMS_SYNC)
                .message("همگام‌سازی تمام شد")
                .read(false)
                .build();

        notificationRepository.save(notification);
    }

    // ایجاد اعلان یادآوری تکلیف
    @Transactional
    public boolean createTaskReminder(Task task, ReminderOffset offset) {

        if (task.getId() == null ||
                task.getDueDate() == null ||
                task.getStatus() == TaskStatus.DONE) {
            return false;
        }

        String deduplicationKey =
                task.getId() + "_" + offset.name();

        if (notificationRepository.existsByDeduplicationKey(deduplicationKey)) {
            return false;
        }

        String reminderText = offset == ReminderOffset.ONE_DAY
                ? "یک روز"
                : "یک ساعت";

        Notification notification = Notification.builder()
                .user(task.getUser())
                .task(task)
                .type(NotificationType.TASK_REMINDER)
                .message("مهلت انجام «" + task.getTitle()
                        + "» تا " + reminderText + " دیگر به پایان می‌رسد.")
                .read(false)
                .reminderOffset(offset)
                .deduplicationKey(deduplicationKey)
                .build();

        notificationRepository.save(notification);

        return true;
    }
}