// ir\pgu\academic\repository\StudentAcademicSummaryRepository.java
package ir.pgu.academic.repository;

import ir.pgu.academic.model.StudentAcademicSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface StudentAcademicSummaryRepository extends JpaRepository<StudentAcademicSummary, Long> {
    Optional<StudentAcademicSummary> findByUserId(Long userId);
}