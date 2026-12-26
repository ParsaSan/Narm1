package ir.pgu.notification.model;

import ir.pgu.user.model.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "reminder_settings",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_reminder_settings_user",
                        columnNames = "user_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReminderSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "one_day_before", nullable = false)
    @Builder.Default
    private boolean oneDayBefore = true;

    @Column(name = "one_hour_before", nullable = false)
    @Builder.Default
    private boolean oneHourBefore = true;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onPrePersist() {
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onPreUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}