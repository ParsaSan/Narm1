package ir.pgu.course.repository;

import ir.pgu.course.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findByType(String type);

    List<Course> findByTitleContainingIgnoreCaseOrEnglishTitleContainingIgnoreCaseOrCodeContainingIgnoreCaseOrInstructorContainingIgnoreCase(
            String title, String englishTitle, String code, String instructor
    );

    List<Course> findByInstructorId(Long instructorId);
}