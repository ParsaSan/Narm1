package ir.pgu.notification.controller;

import ir.pgu.notification.dto.NotificationResponse;
import ir.pgu.notification.dto.ReminderSettingRequest;
import ir.pgu.notification.dto.ReminderSettingResponse;
import ir.pgu.notification.service.NotificationService;
import ir.pgu.user.model.User;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // دریافت تمام اعلان‌ها
    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getNotifications(
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                notificationService.getNotifications(currentUser)
        );
    }

    // تعداد اعلان‌های خوانده‌نشده
    @GetMapping("/unread-count")
    public ResponseEntity<Long> getUnreadCount(
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                notificationService.getUnreadCount(currentUser)
        );
    }

    // خوانده‌شده کردن یک اعلان
    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal User currentUser
    ) {
        notificationService.markAsRead(id, currentUser);

        return ResponseEntity.noContent().build();
    }

    // خوانده‌شده کردن تمام اعلان‌ها
    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(
            @AuthenticationPrincipal User currentUser
    ) {
        notificationService.markAllAsRead(currentUser);

        return ResponseEntity.noContent().build();
    }

    // دریافت تنظیمات یادآوری
    @GetMapping("/settings")
    public ResponseEntity<ReminderSettingResponse> getSettings(
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                notificationService.getSettings(currentUser)
        );
    }

    // تغییر تنظیمات یادآوری
    @PutMapping("/settings")
    public ResponseEntity<ReminderSettingResponse> updateSettings(
            @RequestBody ReminderSettingRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        return ResponseEntity.ok(
                notificationService.updateSettings(currentUser, request)
        );
    }
}