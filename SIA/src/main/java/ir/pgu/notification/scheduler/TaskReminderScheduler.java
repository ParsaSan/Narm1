package ir.pgu.notification.scheduler;

import ir.pgu.notification.model.ReminderOffset;
import ir.pgu.notification.model.ReminderSetting;
import ir.pgu.notification.repository.ReminderSettingRepository;
import ir.pgu.notification.service.NotificationService;
import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TaskReminderScheduler {

    private final TaskRepository taskRepository;
    private final ReminderSettingRepository reminderSettingRepository;
    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 60000)
    public void checkTaskReminders() {

        LocalDateTime now = LocalDateTime.now();

        List<Task> tasks =
                taskRepository.findByDueDateAfterAndStatusNot(
                        now,
                        TaskStatus.DONE
                );

        for (Task task : tasks) {

            ReminderSetting setting = reminderSettingRepository
                    .findByUser(task.getUser())
                    .orElse(null);

            boolean oneDayEnabled =
                    setting == null || setting.isOneDayBefore();

            boolean oneHourEnabled =
                    setting == null || setting.isOneHourBefore();

            LocalDateTime dueDate = task.getDueDate();

            // یادآوری یک روز قبل
            if (oneDayEnabled &&
                    !now.isBefore(dueDate.minusDays(1))) {

                createReminderSafely(
                        task,
                        ReminderOffset.ONE_DAY
                );
            }

            // یادآوری یک ساعت قبل
            if (oneHourEnabled &&
                    !now.isBefore(dueDate.minusHours(1))) {

                createReminderSafely(
                        task,
                        ReminderOffset.ONE_HOUR
                );
            }
        }
    }

    private void createReminderSafely(
            Task task,
            ReminderOffset offset
    ) {
        try {
            notificationService.createTaskReminder(task, offset);

        } catch (DataIntegrityViolationException exception) {
            // احتمالاً اعلان توسط اجرای هم‌زمان دیگری ثبت شده است.
        }
    }
}