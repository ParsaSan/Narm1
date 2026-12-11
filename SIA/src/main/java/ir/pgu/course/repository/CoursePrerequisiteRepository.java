
package ir.pgu.course.repository;

import ir.pgu.course.model.CoursePrerequisite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoursePrerequisiteRepository
        extends JpaRepository<CoursePrerequisite, Long> {

    List<CoursePrerequisite> findByCourseId(Long courseId);

    boolean existsByCourseIdAndPrerequisiteId(
            Long courseId,
            Long prerequisiteId
    );
}
