package ir.pgu.instructor.service;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.enrollment.EligibleCourseService;
import ir.pgu.instructor.dto.CourseReviewsResponse;
import ir.pgu.instructor.dto.ReviewRequest;
import ir.pgu.instructor.dto.ReviewResponse;
import ir.pgu.instructor.model.Instructor;
import ir.pgu.instructor.model.InstructorReview;
import ir.pgu.instructor.repository.InstructorRepository;
import ir.pgu.instructor.repository.InstructorReviewRepository;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.report.service.ContentFilterService;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InstructorReviewService {

    private final InstructorReviewRepository reviewRepository;
    private final InstructorRepository instructorRepository;
    private final CourseRepository courseRepository;
    private final EnrolledCourseRepository enrolledCourseRepository;
    private final ContentFilterService contentFilterService;

    @Transactional(readOnly = true)
    public CourseReviewsResponse getCourseReviews(Long courseId, User currentUser) {
        Course course = findCourse(courseId);
        Instructor instructor = resolveCourseInstructor(course);

        List<InstructorReview> reviews =
                reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId);

        Map<Integer, Long> distribution = buildEmptyDistribution();
        long sum = 0;
        for (InstructorReview r : reviews) {
            distribution.merge(r.getRating(), 1L, Long::sum);
            sum += r.getRating();
        }

        long total = reviews.size();
        double average = total == 0 ? 0.0 : Math.round(((double) sum / total) * 100.0) / 100.0;

        List<ReviewResponse> reviewDtos = reviews.stream()
                .map(r -> toDto(r, currentUser))
                .toList();

        ReviewResponse myReview = reviewDtos.stream()
                .filter(ReviewResponse::isMine)
                .findFirst()
                .orElse(null);

        return new CourseReviewsResponse(
                course.getId(),
                instructor.getId(),
                instructor.getName(),
                average,
                total,
                distribution,
                myReview,
                reviewDtos
        );
    }

    @Transactional
    public ReviewResponse createReview(Long courseId, ReviewRequest request, User currentUser) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requirePassedOrCurrent(currentUser, courseId);
        contentFilterService.validateClean(request.getComment());
        Instructor instructor = resolveCourseInstructor(course);

        boolean alreadyReviewed = reviewRepository.existsByUserIdAndInstructorIdAndCourseId(
                currentUser.getId(), instructor.getId(), courseId
        );
        if (alreadyReviewed) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "شما قبلاً برای این استاد در این درس نظر ثبت کرده‌اید."
            );
        }

        InstructorReview review = new InstructorReview();
        review.setInstructor(instructor);
        review.setCourse(course);
        review.setUser(currentUser);
        review.setRating(request.getRating());
        review.setComment(cleanComment(request.getComment()));

        InstructorReview saved = reviewRepository.save(review);
        return toDto(saved, currentUser);
    }

    @Transactional
    public ReviewResponse updateOwnReview(Long courseId, ReviewRequest request, User currentUser) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requirePassedOrCurrent(currentUser, courseId);
        contentFilterService.validateClean(request.getComment());
        Instructor instructor = resolveCourseInstructor(course);

        InstructorReview review = reviewRepository
                .findByUserIdAndInstructorIdAndCourseId(
                        currentUser.getId(), instructor.getId(), courseId
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "نظری از شما برای این درس پیدا نشد."
                ));

        review.setRating(request.getRating());
        review.setComment(cleanComment(request.getComment()));

        InstructorReview saved = reviewRepository.save(review);
        return toDto(saved, currentUser);
    }

    @Transactional
    public void deleteOwnReview(Long courseId, User currentUser) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        Instructor instructor = resolveCourseInstructor(course);

        InstructorReview review = reviewRepository
                .findByUserIdAndInstructorIdAndCourseId(
                        currentUser.getId(), instructor.getId(), courseId
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "نظری از شما برای این درس پیدا نشد."
                ));

        reviewRepository.delete(review);
    }

    public ReviewResponse toDto(InstructorReview review, User currentUser) {
        User author = review.getUser();
        boolean isAdmin = currentUser != null && currentUser.getRole() == Role.ADMIN;
        boolean isMine = currentUser != null
                && currentUser.getId() != null
                && author.getId().equals(currentUser.getId());

        String authorName = null;
        if (isAdmin) {
            String first = author.getFirstName() == null ? "" : author.getFirstName();
            String last = author.getLastName() == null ? "" : author.getLastName();
            String full = (first + " " + last).trim();
            authorName = full.isEmpty() ? author.getStudentNumber() : full;
        }

        return new ReviewResponse(
                review.getId(),
                review.getCourse().getId(),
                review.getCourse().getTitle(),
                review.getInstructor().getId(),
                review.getInstructor().getName(),
                review.getRating(),
                review.getComment(),
                authorName,
                isMine,
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "احراز هویت الزامی است.");
        }
    }

    private void requirePassedOrCurrent(User currentUser, Long courseId) {
        boolean eligible = enrolledCourseRepository.existsByStudentUserIdAndCourseIdAndAcademicStatusIn(
                currentUser.getId(),
                courseId,
                EligibleCourseService.ELIGIBLE
        );
        if (!eligible) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "برای ثبت نظر باید درس را گذرانده یا اخذ کرده باشید."
            );
        }
    }

    private Course findCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "درس موردنظر پیدا نشد."
                ));
    }

    private Instructor resolveCourseInstructor(Course course) {
        if (course.getInstructorId() != null) {
            return instructorRepository.findById(course.getInstructorId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "استاد این درس پیدا نشد."
                    ));
        }

        if (course.getInstructor() != null && !course.getInstructor().isBlank()) {
            return instructorRepository.findByNameIgnoreCase(course.getInstructor().trim())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "استاد این درس پیدا نشد."
                    ));
        }

        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "برای این درس استادی ثبت نشده است.");
    }

    private String cleanComment(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.trim();
    }

    private Map<Integer, Long> buildEmptyDistribution() {
        Map<Integer, Long> map = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            map.put(star, 0L);
        }
        return map;
    }
}