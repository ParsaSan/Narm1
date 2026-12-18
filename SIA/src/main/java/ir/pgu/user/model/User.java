package ir.pgu.user.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String firstName;

    private String lastName;

    private String nickname;

    @Column(unique = true, nullable = false)
    private String studentNumber;

    @Column(unique = true)
    private String phoneNumber;

    // رمز عبور برای کاربران LMS نال‌پذیر است
    @Column(nullable = true)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.STUDENT;

    // منبع ورود کاربر: لوکال یا سامانه مودل
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuthSource authSource = AuthSource.LOCAL;

    private LocalDateTime createdAt;

    @PrePersist
    public void setTime() {
        createdAt = LocalDateTime.now();
    }
}