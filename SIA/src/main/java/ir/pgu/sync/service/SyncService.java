package ir.pgu.sync.service;

import ir.pgu.lms.model.LmsConnection;
import ir.pgu.lms.repository.LmsConnectionRepository;
import ir.pgu.lms.service.LmsTaskSyncService;
import ir.pgu.security.AesCryptoUtil;
import ir.pgu.sync.dto.SyncStatusDto;
import ir.pgu.sync.dto.SyncStatusDto.SyncState;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import ir.pgu.notification.service.NotificationService;

@Slf4j
@Service
@RequiredArgsConstructor
public class SyncService {

    private final LmsTaskSyncService lmsTaskSyncService;
    private final ErpSyncService erpSyncService;
    private final LmsConnectionRepository lmsConnectionRepository;
    private final AesCryptoUtil aesCryptoUtil;
    private final NotificationService notificationService;

    // نگه‌داری وضعیت سینک هر کاربر در حافظه برای پاسخ‌دهی سریع به Polling فرانت
    private final Map<Long, SyncStatusDto> statusCache = new ConcurrentHashMap<>();

    /**
     * اجرای غیرهمزمان و موازی همگام‌سازی LMS و ERP پس از لاگین
     * (به‌صورت مستقل و بدون ذخیره رمز در دیتابیس)
     */
    public void triggerBackgroundSync(User user, String temporaryPassword) {
        log.info("Triggered background sync for user: {}", user.getStudentNumber());

        CompletableFuture.runAsync(() -> syncLmsInternal(user));

        if (temporaryPassword != null && !temporaryPassword.isBlank()) {
            CompletableFuture.runAsync(() -> syncErpInternal(user, temporaryPassword));
        }
    }

    /**
     * اجرای همگام‌سازی مودل
     */
    public void syncLms(User user) {
        CompletableFuture.runAsync(() -> syncLmsInternal(user));
    }

    /**
     * اجرای همگام‌سازی ERP با رمزی که کاربر در دکمه به‌روزرسانی دستی وارد کرده
     */
    public void syncErp(User user, String password) {
        CompletableFuture.runAsync(() -> syncErpInternal(user, password));
    }

    private void syncLmsInternal(User user) {
        SyncStatusDto status = getOrCreateStatus(user.getId());
        status.setLmsStatus(SyncState.IN_PROGRESS);
        status.setLmsMessage("در حال دریافت اطلاعات از LMS...");

        try {
            LmsConnection conn = lmsConnectionRepository.findByUser(user)
                    .orElseThrow(() -> new IllegalStateException("اطلاعات اتصال LMS یافت نشد."));

            String decryptedToken = aesCryptoUtil.decrypt(conn.getEncryptedToken());
            lmsTaskSyncService.syncUserTasks(user, decryptedToken);

            conn.setLastSyncedAt(LocalDateTime.now());
            lmsConnectionRepository.save(conn);

            notificationService.createLmsSyncNotification(user);

            status.setLmsStatus(SyncState.SUCCESS);
            status.setLmsMessage("همگام‌سازی تکالیف با موفقیت انجام شد.");
            status.setLastLmsSync(LocalDateTime.now());
        } catch (Exception e) {
            log.error("LMS sync failed for user {}: {}", user.getStudentNumber(), e.getMessage());
            status.setLmsStatus(SyncState.FAILED);
            status.setLmsMessage("به‌روزرسانی LMS انجام نشد: " + e.getMessage());
        }
    }

    private void syncErpInternal(User user, String password) {
        SyncStatusDto status = getOrCreateStatus(user.getId());
        status.setErpStatus(SyncState.IN_PROGRESS);
        status.setErpMessage("در حال دریافت دروس و نمرات از ERP...");

        try {
            erpSyncService.sync(user, password);

            status.setErpStatus(SyncState.SUCCESS);
            status.setErpMessage("اطلاعات کارنامه و دروس با موفقیت به‌روز شد.");
            status.setLastErpSync(LocalDateTime.now());
        } catch (Exception e) {
            log.error("ERP sync failed for user {}: {}", user.getStudentNumber(), e.getMessage());
            status.setErpStatus(SyncState.FAILED);
            status.setErpMessage("به‌روزرسانی ERP انجام نشد.");
        }
    }

    public SyncStatusDto getStatus(Long userId) {
        return getOrCreateStatus(userId);
    }

    private SyncStatusDto getOrCreateStatus(Long userId) {
        return statusCache.computeIfAbsent(userId, id -> SyncStatusDto.builder()
                .lmsStatus(SyncState.IDLE)
                .erpStatus(SyncState.IDLE)
                .build());
    }
}