package ir.pgu.academic.model;

import ir.pgu.user.model.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_academic_summaries")
@Getter @Setter @NoArgsConstructor
public class StudentAcademicSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    private int totalPassedUnits;
    private int totalSelectedUnits;

    @Column(precision = 6, scale = 2)
    private BigDecimal cumulativeGpa;

    private LocalDateTime syncedAt;
}