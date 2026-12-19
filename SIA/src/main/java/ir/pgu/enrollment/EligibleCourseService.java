
package ir.pgu.enrollment;

import ir.pgu.course.dto.CourseResponse;
import ir.pgu.course.model.Course;
import ir.pgu.profile.model.AcademicStatus;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EligibleCourseService {

    public static final List<AcademicStatus> ELIGIBLE =
        List.of(AcademicStatus.PASSED, AcademicStatus.CURRENT, AcademicStatus.FAILED);

    private final EnrolledCourseRepository enrolledRepository;

    /**
     * دریافت درس‌های مجاز برای آپلود جزوه
     */
    public List<CourseResponse> getEligibleCourses(Long userId) {
        return enrolledRepository
                .findByStudentUserIdAndAcademicStatusIn(userId, ELIGIBLE)
                .stream()
                .map(e -> {
                    Course c = e.getCourse();
                    return new CourseResponse(
                            c.getId(), c.getCode(), c.getTitle(), c.getEnglishTitle(),
                            c.getDescription(), c.getUnits(), c.getType(),
                            c.getInstructor(), true);
                })
                .toList();
    }

    /**
     * بررسی مجاز بودن دانشجو برای یک درس
     */
    public boolean isEligible(Long userId, Long courseId) {
        return enrolledRepository
                .existsByStudentUserIdAndCourseIdAndAcademicStatusIn(
                        userId, courseId, ELIGIBLE);
    }

    /**
     * بررسی دسترسی کاربر به یک درس
     */
    public boolean canAccess(User currentUser, Long courseId) {

        if (currentUser == null || courseId == null) {
            return false;
        }

        if (currentUser.getRole() == null) {
            return false;
        }

        if (currentUser.getRole() == Role.ADMIN) {
            return true;
        }

        return isEligible(currentUser.getId(), courseId);
    }
}
