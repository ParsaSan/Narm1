package ir.pgu.academic.model;

import ir.pgu.user.model.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "academic_terms",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "term_code"}))
@Getter @Setter @NoArgsConstructor
public class AcademicTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "term_code", nullable = false, length = 10)
    private String termCode;          // مثل 14051

    private boolean summer;           // رقم آخر کد ترم = 3

    private int selectedUnits;
    private int passedUnits;
    private int failedUnits;
    private int effectiveUnits;

    @Column(precision = 6, scale = 2)
    private BigDecimal gpa;           // معدل ترم؛ null برای ترم جاری

    @Column(precision = 6, scale = 2)
    private BigDecimal annualGpa;

    @Column(precision = 6, scale = 2)
    private BigDecimal cumulativeGpa;
}