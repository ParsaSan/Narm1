package ir.pgu.task.dto;

import ir.pgu.task.model.TaskSource;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.model.TaskType;

import java.time.LocalDateTime;

public class TaskResponse {

    private final Long id;
    private final String title;
    private final String description;
    private final TaskType type;
    private final TaskStatus status;
    private final LocalDateTime dueDate;
    private final Long courseId;
    private final String courseName;
    private final TaskSource source;
    private final String externalId;

    public TaskResponse(
            Long id,
            String title,
            String description,
            TaskType type,
            TaskStatus status,
            LocalDateTime dueDate,
            Long courseId,
            String courseName,
            TaskSource source,
            String externalId
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.type = type;
        this.status = status;
        this.dueDate = dueDate;
        this.courseId = courseId;
        this.courseName = courseName;
        this.source = source;
        this.externalId = externalId;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskType getType() {
        return type;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public LocalDateTime getDueDate() {
        return dueDate;
    }

    public Long getCourseId() {
        return courseId;
    }

    public String getCourseName() {
        return courseName;
    }

    public TaskSource getSource() {
        return source;
    }

    public String getExternalId() {
        return externalId;
    }
}