package ir.pgu.lms.service;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.lms.client.LmsClient;
import ir.pgu.lms.dto.LmsEventDto;
import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskSource;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.model.TaskType;
import ir.pgu.task.repository.TaskRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Optional;


@Slf4j
@Service
@RequiredArgsConstructor
public class LmsTaskSyncService {

    private final LmsClient lmsClient;
    private final TaskRepository taskRepository;
    private final CourseRepository courseRepository;

    /**
     * همگام‌سازی تکالیف کاربر از سامانه LMS
     * @param user کاربری که تکالیفش همگام می‌شود
     * @param rawLmsToken توکن معتبر LMS
     * @return تعداد تکالیف بررسی/به‌روزرسانی شده
     */
    @Transactional
    public int syncUserTasks(User user, String rawLmsToken) {

        var pending = new HashMap<Long, Task>();
        for (Task task : taskRepository.findByUserAndSourceAndStatusNot(user, TaskSource.LMS, TaskStatus.DONE)) {
            String id = task.getExternalId();
            if (id == null) continue;
            try {
                long eventId = Long.parseLong(id);
                if (eventId > 0 && id.equals(Long.toString(eventId))) pending.put(eventId, task);
            } catch (NumberFormatException ignored) {
                // Legacy records without a Moodle event ID cannot be matched safely.
            }
        }

        var sync = lmsClient.fetchForSync(rawLmsToken, pending.keySet());
        int syncedCount = 0;
        // A historical lookup provides evidence of completion only, never replacement metadata.
        for (Long id : sync.confirmedMissingIds()) {
            Task task = pending.get(id);
            if (task == null) continue;
            task.setStatus(TaskStatus.DONE);
            taskRepository.save(task);
            syncedCount++;
        }
        for (LmsEventDto event : sync.events()) {
            if (event.getExternalId() == null) continue;

            String externalId = String.valueOf(event.getExternalId());
            Optional<Task> existingTaskOpt = taskRepository.findByUserAndSourceAndExternalId(user, TaskSource.LMS, externalId);

            // تطبیق اختیاری درس با پایگاه داده دروس داخلی بر اساس نام درس
            Course matchedCourse = matchCourseByName(event.getCourseName());

            // تشخیص نوع تکلیف (آزمون یا تمرین)
            TaskType type = resolveTaskType(event.getTitle());

            if (existingTaskOpt.isPresent()) {
                Task existing = existingTaskOpt.get();
                if (event.isCompletionConfirmed()) existing.setStatus(TaskStatus.DONE);
                existing.setTitle(event.getTitle());
                existing.setDescription(event.getDescription());
                existing.setDueDate(event.getDueDate());
                existing.setCourseName(event.getCourseName());
                if (matchedCourse != null) {
                    existing.setCourse(matchedCourse);
                }
                taskRepository.save(existing);
            } else {
                Task newTask = Task.builder()
                        .user(user)
                        .title(event.getTitle())
                        .description(event.getDescription())
                        .type(type)
                        .status(event.isCompletionConfirmed() ? TaskStatus.DONE : TaskStatus.TODO)
                        .dueDate(event.getDueDate())
                        .course(matchedCourse)
                        .courseName(event.getCourseName())
                        .source(TaskSource.LMS)
                        .externalId(externalId)
                        .build();
                taskRepository.save(newTask);
            }
            syncedCount++;
        }

        log.info("Synced {} LMS tasks", syncedCount);
        return syncedCount;
    }

    /**
     * تطبیق هوشمند نام درس مودل با دروس موجود در دیتابیس
     */
    private Course matchCourseByName(String lmsCourseName) {
        if (lmsCourseName == null || lmsCourseName.isBlank()) return null;
        try {
            return courseRepository.findAll().stream()
                    .filter(c -> c.getTitle() != null && lmsCourseName.contains(c.getTitle()))
                    .findFirst()
                    .orElse(null);
        } catch (Exception e) {
            log.warn("Could not match LMS course");
            return null;
        }
    }

    /**
     * تشخیص نوع رویداد از روی عنوان (آزمون/کوییز یا تمرین معمولی)
     */
    private TaskType resolveTaskType(String title) {
        if (title == null) return TaskType.ASSIGNMENT;
        String lower = title.toLowerCase();
        if (lower.contains("امتحان") || lower.contains("آزمون") || lower.contains("کوییز") || lower.contains("quiz") || lower.contains("exam")) {
            return TaskType.EXAM;
        }
        return TaskType.ASSIGNMENT;
    }
}