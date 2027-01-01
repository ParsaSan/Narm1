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
import ir.pgu.user.repository.UserRepository;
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
    private final UserRepository userRepository;
    private final ContentFilterService contentFilterService;

    @Transactional(readOnly = true)
    public CourseReviewsResponse getCourseReviews(Long courseId, User currentUser) {
        Course course = findCourse(courseId);
        Instructor instructor = course.getInstructorId() == null
                && (course.getInstructor() == null || course.getInstructor().isBlank())
                ? null : resolveCourseInstructor(course);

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

        String myNickname = currentUser != null ? currentUser.getNickname() : null;

        return new CourseReviewsResponse(
                course.getId(),
                instructor == null ? null : instructor.getId(),
                instructor == null ? null : instructor.getName(),
                average,
                total,
                distribution,
                myNickname,
                myReview,
                reviewDtos
        );
    }

    @Transactional
    public ReviewResponse createReview(Long courseId, ReviewRequest request, User currentUser) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requirePassedOrCurrent(currentUser, courseId);
        contentFilterService.validateClean(request.getComment(), request.getNickname());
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

        User updatedUser = updateNicknameIfProvided(currentUser, request.getNickname());

        InstructorReview review = new InstructorReview();
        review.setInstructor(instructor);
        review.setCourse(course);
        review.setUser(updatedUser);
        review.setRating(request.getRating());
        review.setComment(cleanComment(request.getComment()));
        review.setUseRealName(Boolean.TRUE.equals(request.getUseRealName()));

        InstructorReview saved = reviewRepository.save(review);
        return toDto(saved, updatedUser);
    }

    @Transactional
    public ReviewResponse updateOwnReview(Long courseId, ReviewRequest request, User currentUser) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requirePassedOrCurrent(currentUser, courseId);
        contentFilterService.validateClean(request.getComment(), request.getNickname());
        Instructor instructor = resolveCourseInstructor(course);

        InstructorReview review = reviewRepository
                .findByUserIdAndInstructorIdAndCourseId(
                        currentUser.getId(), instructor.getId(), courseId
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "نظری از شما برای این درس پیدا نشد."
                ));

        User updatedUser = updateNicknameIfProvided(currentUser, request.getNickname());

        review.setUser(updatedUser);
        review.setRating(request.getRating());
        review.setComment(cleanComment(request.getComment()));
        review.setUseRealName(Boolean.TRUE.equals(request.getUseRealName()));

        InstructorReview saved = reviewRepository.save(review);
        return toDto(saved, updatedUser);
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

        String realFullName = formatUserName(author);
        boolean useRealName = review.isUseRealName();

        String displayName;
        if (useRealName) {
            displayName = realFullName;
        } else if (author.getNickname() != null && !author.getNickname().isBlank()) {
            displayName = author.getNickname().trim();
        } else {
            displayName = "دانشجوی ناشناس";
        }

        String authorName = isAdmin ? realFullName : null;

        return new ReviewResponse(
                review.getId(),
                review.getCourse().getId(),
                review.getCourse().getTitle(),
                review.getInstructor().getId(),
                review.getInstructor().getName(),
                review.getRating(),
                review.getComment(),
                displayName,
                useRealName,
                authorName,
                isMine,
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }

    private User updateNicknameIfProvided(User currentUser, String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return currentUser;
        }
        String cleanNickname = nickname.trim();
        User managedUser = userRepository.findById(currentUser.getId()).orElse(currentUser);
        managedUser.setNickname(cleanNickname);
        return userRepository.save(managedUser);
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

    private String formatUserName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName();
        String last = user.getLastName() == null ? "" : user.getLastName();
        String full = (first + " " + last).trim();
        return full.isEmpty() ? user.getStudentNumber() : full;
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