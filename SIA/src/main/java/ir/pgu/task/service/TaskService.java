package ir.pgu.task.service;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.task.dto.TaskRequest;
import ir.pgu.task.dto.TaskResponse;
import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskSource;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.model.TaskType;
import ir.pgu.task.repository.TaskRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final CourseRepository courseRepository;

    // ایجاد تسک دستی
    @Transactional
    public TaskResponse createTask(TaskRequest request, User currentUser) {

        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Task title is required"
            );
        }

        Course course = findCourse(request.getCourseId());

        Task task = Task.builder()
                .user(currentUser)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .type(request.getType() != null
                        ? request.getType()
                        : TaskType.ASSIGNMENT)
                .status(TaskStatus.TODO)
                .dueDate(request.getDueDate())
                .course(course)
                .courseName(course != null ? course.getTitle() : null)
                .source(TaskSource.MANUAL)
                .build();

        return toResponse(taskRepository.save(task));
    }

    // دریافت تسک‌های کاربر با فیلترهای اختیاری
    @Transactional(readOnly = true)
    public List<TaskResponse> getTasks(
            User currentUser,
            TaskStatus status,
            TaskType type,
            TaskSource source,
            Long courseId
    ) {
        return taskRepository.findTasksByFilters(
                currentUser, status, type, source, courseId
        ).stream().map(this::toResponse).toList();
    }

    // ویرایش تسک دستی
    @Transactional
    public TaskResponse updateTask(
            Long taskId,
            TaskRequest request,
            User currentUser
    ) {
        Task task = getTaskForOwner(taskId, currentUser);

        if (task.getSource() == TaskSource.LMS) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "LMS tasks cannot be edited"
            );
        }

        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Task title is required"
            );
        }

        Course course = findCourse(request.getCourseId());

        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription());
        task.setType(request.getType() != null
                ? request.getType()
                : task.getType());
        task.setDueDate(request.getDueDate());
        task.setCourse(course);
        task.setCourseName(course != null ? course.getTitle() : null);

        return toResponse(taskRepository.save(task));
    }

    // حذف تسک دستی
    @Transactional
    public void deleteTask(Long taskId, User currentUser) {

        Task task = getTaskForOwner(taskId, currentUser);

        if (task.getSource() == TaskSource.LMS) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "LMS tasks cannot be deleted"
            );
        }

        taskRepository.delete(task);
    }

    // تغییر وضعیت تسک
    @Transactional
    public TaskResponse updateTaskStatus(
            Long taskId,
            TaskStatus status,
            User currentUser
    ) {
        if (status == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Status is required"
            );
        }

        Task task = getTaskForOwner(taskId, currentUser);

        task.setStatus(status);

        return toResponse(taskRepository.save(task));
    }

    // دریافت تسک‌هایی که موعدشان هنوز نرسیده است
    @Transactional(readOnly = true)
    public List<TaskResponse> getUpcomingTasks(User currentUser) {

        return taskRepository
                .findByUserAndDueDateGreaterThanEqualAndStatusNotOrderByDueDateAsc(
                        currentUser,
                        LocalDateTime.now(),
                        TaskStatus.DONE
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // بررسی مالکیت تسک
    private Task getTaskForOwner(Long taskId, User currentUser) {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Task not found"
                ));

        if (!task.getUser().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Task not found"
            );
        }

        return task;
    }

    // پیدا کردن درس انتخاب‌شده
    private Course findCourse(Long courseId) {

        if (courseId == null) {
            return null;
        }

        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found"
                ));
    }

    // تبدیل موجودیت Task به TaskResponse
    private TaskResponse toResponse(Task task) {

        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getType(),
                task.getStatus(),
                task.getDueDate(),
                task.getCourse() != null
                        ? task.getCourse().getId()
                        : null,
                task.getCourseName(),
                task.getSource(),
                task.getExternalId()
        );
    }
}