
package ir.pgu.course.service;

import ir.pgu.course.dto.CourseAccessResult;
import ir.pgu.course.model.Course;
import ir.pgu.course.model.CoursePrerequisite;
import ir.pgu.course.model.CurriculumRule;
import ir.pgu.course.repository.CoursePrerequisiteRepository;
import ir.pgu.course.repository.CurriculumRuleRepository;
import ir.pgu.profile.model.AcademicStatus;
import ir.pgu.profile.model.StudentProfile;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CourseAccessService {

    private final CoursePrerequisiteRepository prerequisiteRepository;
    private final CurriculumRuleRepository curriculumRuleRepository;
    private final EnrolledCourseRepository enrolledCourseRepository;
    private final StudentProfileRepository studentProfileRepository;

    public CourseAccessResult checkAccess(User user, Course course) {

        if (user == null || user.getId() == null || course == null
                || course.getId() == null) {
            return new CourseAccessResult(
                    false, "اطلاعات کاربر یا درس معتبر نیست."
            );
        }

        if (user.getRole() == Role.ADMIN) {
            return new CourseAccessResult(true, null);
        }

        List<CoursePrerequisite> prerequisites =
                prerequisiteRepository.findByCourseId(course.getId());

        for (CoursePrerequisite prerequisite : prerequisites) {

            Long prerequisiteId = prerequisite.getPrerequisite().getId();

            boolean passed = enrolledCourseRepository
                    .existsByStudentUserIdAndCourseIdAndAcademicStatusIn(
                            user.getId(),
                            prerequisiteId,
                            List.of(AcademicStatus.PASSED)
                    );

            if (!passed) {
                return new CourseAccessResult(
                        false,
                        "پیش‌نیاز درس گذرانده نشده است."
                );
            }
        }

        List<CurriculumRule> rules =
                curriculumRuleRepository.findByCourseId(course.getId());

        if (rules.isEmpty()) {
            return new CourseAccessResult(true, null);
        }

        StudentProfile profile = studentProfileRepository
                .findByUserId(user.getId())
                .orElse(null);

        if (profile == null) {
            return new CourseAccessResult(
                    false,
                    "اطلاعات پروفایل دانشجو ثبت نشده است."
            );
        }

        for (CurriculumRule rule : rules) {

            boolean majorMatches =
                    rule.getAllowedMajor() == null
                            || rule.getAllowedMajor().isBlank()
                            || rule.getAllowedMajor().trim()
                            .equalsIgnoreCase(profile.getMajor());

            boolean yearMatches =
                    rule.getMinEntryYear() == null
                            || profile.getEntryYear() >= rule.getMinEntryYear();

            if (majorMatches && yearMatches) {
                return new CourseAccessResult(true, null);
            }
        }

        return new CourseAccessResult(
                false,
                "رشته یا سال ورودی شما با شرایط این درس مطابقت ندارد."
        );
    }
}
