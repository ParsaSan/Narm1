
package ir.pgu.course.repository;

import ir.pgu.course.model.CurriculumRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CurriculumRuleRepository
        extends JpaRepository<CurriculumRule, Long> {

    List<CurriculumRule> findByCourseId(Long courseId);

    boolean existsByCourseIdAndAllowedMajor(
            Long courseId,
            String allowedMajor
    );
}
