package ir.pgu.dashboard.model;

import ir.pgu.user.model.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recent_course_visits",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_recent_course_user_course",
                        columnNames = {"user_id", "course_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_recent_course_user_visited",
                        columnList = "user_id, last_visited_at"
                )
        }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecentCourse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    private String title;

    private String instructor;

    private LocalDateTime lastVisitedAt;
}