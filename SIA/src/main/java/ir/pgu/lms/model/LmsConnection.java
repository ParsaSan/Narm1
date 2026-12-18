package ir.pgu.lms.model;

import ir.pgu.user.model.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "lms_connections")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LmsConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "moodle_user_id")
    private Long moodleUserId;

    // توکن مودل به صورت رشته رمزنگاری‌شده AES نگه‌داری می‌شود
    @Column(name = "encrypted_token", length = 1024)
    private String encryptedToken;

    @Column(name = "failed_attempts", nullable = false)
    @Builder.Default
    private int failedAttempts = 0;

    @Column(name = "last_failed_at")
    private LocalDateTime lastFailedAt;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    public boolean isLockedOut() {
        if (failedAttempts >= 5 && lastFailedAt != null) {
            return lastFailedAt.plusMinutes(10).isAfter(LocalDateTime.now());
        }
        return false;
    }

    public void resetFailedAttempts() {
        this.failedAttempts = 0;
        this.lastFailedAt = null;
    }

    public void recordFailedAttempt() {
        if (lastFailedAt != null && lastFailedAt.plusMinutes(10).isBefore(LocalDateTime.now())) {
            this.failedAttempts = 1;
        } else {
            this.failedAttempts++;
        }
        this.lastFailedAt = LocalDateTime.now();
    }
}