package ir.pgu.instructor.repository;

import ir.pgu.instructor.model.InstructorReview;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InstructorReviewRepository extends JpaRepository<InstructorReview, Long> {

    @EntityGraph(attributePaths = {"user", "instructor", "course"})
    List<InstructorReview> findByCourseIdOrderByCreatedAtDesc(Long courseId);

    @EntityGraph(attributePaths = {"user", "instructor", "course"})
    List<InstructorReview> findByInstructorIdOrderByCreatedAtDesc(Long instructorId);

    Optional<InstructorReview> findByUserIdAndInstructorIdAndCourseId(
            Long userId, Long instructorId, Long courseId
    );

    boolean existsByUserIdAndInstructorIdAndCourseId(
            Long userId, Long instructorId, Long courseId
    );

    @Query("""
            SELECT r.instructor.id, AVG(r.rating), COUNT(r)
            FROM InstructorReview r
            GROUP BY r.instructor.id
            """)
    List<Object[]> findRatingStatsForAllInstructors();

    @Query("""
            SELECT r.rating, COUNT(r)
            FROM InstructorReview r
            WHERE r.instructor.id = :instructorId
            GROUP BY r.rating
            """)
    List<Object[]> findRatingDistributionByInstructorId(@Param("instructorId") Long instructorId);
}