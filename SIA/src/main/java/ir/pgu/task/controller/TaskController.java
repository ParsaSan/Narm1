package ir.pgu.task.controller;

import ir.pgu.task.dto.TaskRequest;
import ir.pgu.task.dto.TaskResponse;
import ir.pgu.task.model.TaskSource;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.model.TaskType;
import ir.pgu.task.service.TaskService;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    // دریافت تسک‌ها با فیلترهای اختیاری
    @GetMapping
    public ResponseEntity<List<TaskResponse>> getTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskType type,
            @RequestParam(required = false) TaskSource source,
            @RequestParam(required = false) Long courseId,
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                taskService.getTasks(currentUser, status, type, source, courseId)
        );
    }

    // ایجاد تسک دستی
    @PostMapping
    public ResponseEntity<TaskResponse> createTask(
            @RequestBody TaskRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(request, currentUser));
    }

    // ویرایش تسک دستی
    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable Long id,
            @RequestBody TaskRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                taskService.updateTask(id, request, currentUser)
        );
    }

    // حذف تسک دستی
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable Long id,
            @AuthenticationPrincipal User currentUser
    ) {
        taskService.deleteTask(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    // تغییر وضعیت تسک
    @PatchMapping("/{id}/status")
    public ResponseEntity<TaskResponse> updateTaskStatus(
            @PathVariable Long id,
            @RequestBody StatusRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                taskService.updateTaskStatus(id, request.getStatus(), currentUser)
        );
    }

    // دریافت تسک‌های آینده
    @GetMapping("/upcoming")
    public ResponseEntity<List<TaskResponse>> getUpcomingTasks(
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                taskService.getUpcomingTasks(currentUser)
        );
    }

    // DTO کوچک برای تغییر وضعیت
    public static class StatusRequest {

        private TaskStatus status;

        public TaskStatus getStatus() {
            return status;
        }

        public void setStatus(TaskStatus status) {
            this.status = status;
        }
    }
}