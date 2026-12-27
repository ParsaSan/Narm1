package ir.pgu.dashboard.service;

import ir.pgu.academic.model.AcademicTerm;
import ir.pgu.academic.model.StudentAcademicSummary;
import ir.pgu.academic.repository.AcademicTermRepository;
import ir.pgu.academic.repository.StudentAcademicSummaryRepository;
import ir.pgu.dashboard.model.Banner;
import ir.pgu.dashboard.model.DashboardStats;
import ir.pgu.dashboard.model.RecentCourse;
import ir.pgu.dashboard.repository.BannerRepository;
import ir.pgu.dashboard.repository.RecentCourseRepository;
import ir.pgu.profile.model.AcademicStatus;
import ir.pgu.profile.model.EnrolledCourse;
import ir.pgu.profile.model.StudentProfile;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.task.dto.TaskResponse;
import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.repository.TaskRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final BannerRepository bannerRepository;
    private final RecentCourseRepository recentCourseRepository;
    private final AcademicTermRepository academicTermRepository;
    private final StudentAcademicSummaryRepository studentAcademicSummaryRepository;
    private final EnrolledCourseRepository enrolledCourseRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final TaskRepository taskRepository;


    public List<Banner> getAllBanners() {
        return bannerRepository.findAll();
    }

    public List<RecentCourse> getRecentCourses(User currentUser) {
        return recentCourseRepository.findTop3ByUserOrderByLastVisitedAtDesc(currentUser);
    }

    @Transactional(readOnly = true)
    public DashboardStats getBasicStats(User currentUser) {

        StudentAcademicSummary summary =
                studentAcademicSummaryRepository
                        .findByUserId(currentUser.getId())
                        .orElse(null);

        int passedUnits = summary != null
                ? summary.getTotalPassedUnits()
                : 0;

        BigDecimal cumulativeGpa = summary != null
                ? summary.getCumulativeGpa()
                : null;

        List<AcademicTerm> terms =
                academicTermRepository.findByUserIdOrderByTermCodeAsc(
                        currentUser.getId()
                );

        int currentTerm = 0;
        List<Double> pastTermGpas = new ArrayList<>();
        List<DashboardStats.TermGrade> termGpas = new ArrayList<>();

        for (AcademicTerm term : terms) {
            // Count regular semesters even when the current GPA is pending.
            if (!term.isSummer()) {
                currentTerm++;
            }
            if (term.getGpa() == null) {
                continue;
            }
            String label = term.isSummer() ? "تابستان" : "ترم " + currentTerm;
            pastTermGpas.add(term.getGpa().doubleValue());
            termGpas.add(new DashboardStats.TermGrade(label, term.getGpa()));
        }

        String gpaTrend = calculateGpaTrend(terms);

        int currentTermUnits = 0;
        int currentTermCoursesCount = 0;

        StudentProfile studentProfile =
                studentProfileRepository
                        .findByUserId(currentUser.getId())
                        .orElse(null);

        if (studentProfile != null) {
            List<EnrolledCourse> currentCourses =
                    enrolledCourseRepository
                            .findByStudentId(studentProfile.getId())
                            .stream()
                            .filter(course ->
                                    course.getAcademicStatus() == AcademicStatus.CURRENT
                            )
                            .toList();

            currentTermCoursesCount = currentCourses.size();

            currentTermUnits = currentCourses.stream()
                    .filter(course -> course.getCourse() != null)
                    .mapToInt(course ->
                            course.getCourse().getUnits() != null
                                    ? course.getCourse().getUnits()
                                    : 0
                    )
                    .sum();
        }

        List<TaskResponse> upcomingTasks =
                taskRepository
                        .findByUserAndDueDateGreaterThanEqualAndStatusNotOrderByDueDateAsc(
                                currentUser,
                                LocalDateTime.now(),
                                TaskStatus.DONE
                        )
                        .stream()
                        .map(this::toTaskResponse)
                        .toList();

        return new DashboardStats(
                currentTerm,
                passedUnits,
                cumulativeGpa,
                currentTermUnits,
                currentTermCoursesCount,
                gpaTrend,
                pastTermGpas,
                termGpas,
                upcomingTasks
        );
    }

    private String calculateGpaTrend(List<AcademicTerm> terms) {

        List<AcademicTerm> termsWithGpa = terms.stream()
                .filter(term -> term.getGpa() != null)
                .toList();

        if (termsWithGpa.size() < 2) {
            return "Ù†Ø§Ù…Ø´Ø®Øµ";
        }

        BigDecimal previousGpa =
                termsWithGpa.get(termsWithGpa.size() - 2).getGpa();

        BigDecimal latestGpa =
                termsWithGpa.get(termsWithGpa.size() - 1).getGpa();

        int comparison = latestGpa.compareTo(previousGpa);

        if (comparison > 0) {
            return "ØµØ¹ÙˆØ¯ÛŒ";
        } else if (comparison < 0) {
            return "Ù†Ø²ÙˆÙ„ÛŒ";
        }

        return "Ø«Ø§Ø¨Øª";
    }

    private TaskResponse toTaskResponse(Task task) {

        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getType(),
                task.getStatus(),
                task.getDueDate(),
                task.getCourse() != null
                        ? task.getCourse().getId()
                        : null,
                task.getCourseName(),
                task.getSource(),
                task.getExternalId()
        );
    }

    public RecentCourse recordCourseVisit(
            User currentUser,
            Long courseId,
            String title,
            String instructor
    ) {
        RecentCourse course = recentCourseRepository
                .findByUserAndCourseId(currentUser, courseId)
                .orElseGet(RecentCourse::new);

        course.setUser(currentUser);
        course.setCourseId(courseId);
        course.setTitle(title);
        course.setInstructor(instructor);
        course.setLastVisitedAt(LocalDateTime.now());

        return recentCourseRepository.save(course);
    }
}
