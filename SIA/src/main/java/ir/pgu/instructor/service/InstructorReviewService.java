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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Objects;
import static ir.pgu.erp.parser.TextNormalizer.normalize;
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
    public CourseReviewsResponse getCourseReviews(Long courseId, User currentUser, Long instructorId) {
        Course course = findCourse(courseId);
        requireAuthenticated(currentUser);
        var all = reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId);
        var roster = roster(course, currentUser, all);
        Instructor instructor = roster.select(instructorId, false);
        List<InstructorReview> reviews = instructor == null ? List.of() : all.stream()
                .filter(r -> instructor.getId().equals(r.getInstructor().getId())).toList();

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
    public ReviewResponse createReview(Long courseId, ReviewRequest request, User currentUser, Long instructorId) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requireContribution(currentUser, courseId);
        contentFilterService.validateClean(request.getComment(), request.getNickname());
        Instructor instructor = roster(course, currentUser, reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId))
                .select(instructorId, true);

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
    public ReviewResponse updateOwnReview(Long courseId, ReviewRequest request, User currentUser, Long instructorId) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requireContribution(currentUser, courseId);
        contentFilterService.validateClean(request.getComment(), request.getNickname());
        Instructor instructor = roster(course, currentUser, reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId))
                .select(instructorId, true);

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
    public void deleteOwnReview(Long courseId, User currentUser, Long instructorId) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        Instructor instructor = roster(course, currentUser, reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId))
                .select(instructorId, true);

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

    private void requireContribution(User currentUser, Long courseId) {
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

    public record Teacher(Long instructorId, String instructorName, boolean myInstructor,
                          boolean canContribute, double averageRating, long totalReviews,
                          Long myReviewId) {}

    private record Roster(Map<Long, Instructor> members, Long personalId, boolean allowed) {
        Instructor select(Long requested, boolean writing) {
            if (requested != null) {
                Instructor selected = members.get(requested);
                if (selected == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "این استاد برای درس ثبت نشده است.");
                return selected;
            }
            if (personalId != null) return members.get(personalId);
            if (members.size() == 1) return members.values().iterator().next();
            if (!writing) return members.values().stream()
                    .min(Comparator.comparing(Instructor::getName)).orElse(null);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "شناسه استاد درس را با instructorId مشخص کنید.");
        }
    }

    // Only course-specific ERP names and existing reviews establish membership.
    // Course-level defaults are a last resort for old records without ERP data.
    private Roster roster(Course course, User user, List<InstructorReview> reviews) {
        var entry = enrolledCourseRepository.findByStudentUserIdAndCourseId(user.getId(), course.getId());
        boolean allowed = entry.map(e -> e.getAcademicStatus())
                .filter(EligibleCourseService.ELIGIBLE::contains).isPresent();
        String mine = allowed ? normalize(entry.orElseThrow().getInstructorName()) : "";
        var names = enrolledCourseRepository.instructorNamesForCourse(course.getId()).stream()
                .map(ir.pgu.erp.parser.TextNormalizer::normalize).filter(n -> !n.isBlank()).distinct().toList();
        var directory = new HashMap<String, List<Instructor>>();
        for (var teacher : instructorRepository.findAll()) {
            directory.computeIfAbsent(normalize(teacher.getName()), k -> new ArrayList<>()).add(teacher);
        }
        var members = new LinkedHashMap<Long, Instructor>();
        for (String name : names) {
            var matches = directory.getOrDefault(name, List.of());
            if (matches.size() == 1) members.put(matches.get(0).getId(), matches.get(0));
        }
        for (var review : reviews) {
            var teacher = review.getInstructor();
            members.put(teacher.getId(), teacher);
        }
        if (names.isEmpty() && members.isEmpty()) {
            if (course.getInstructorId() != null) {
                instructorRepository.findById(course.getInstructorId()).ifPresent(i -> members.put(i.getId(), i));
            } else {
                var old = directory.getOrDefault(normalize(course.getInstructor()), List.of());
                if (old.size() == 1) members.put(old.get(0).getId(), old.get(0));
            }
        }
        var matches = directory.getOrDefault(mine, List.of());
        Long personalId = !mine.isEmpty() && matches.size() == 1 && names.contains(mine)
                ? matches.get(0).getId() : null;
        return new Roster(members, personalId, allowed);
    }

    @Transactional(readOnly = true)
    public List<Teacher> teachers(Long courseId, User user) {
        requireAuthenticated(user);
        Course course = findCourse(courseId);
        var all = reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId);
        var roster = roster(course, user, all);
        var grouped = all.stream().collect(java.util.stream.Collectors.groupingBy(r -> r.getInstructor().getId()));
        return roster.members().values().stream().map(i -> {
            var rows = grouped.getOrDefault(i.getId(), List.of());
            double avg = rows.stream().mapToInt(InstructorReview::getRating).average().orElse(0);
            Long own = rows.stream().filter(r -> user.getId().equals(r.getUser().getId()))
                    .map(InstructorReview::getId).findFirst().orElse(null);
            return new Teacher(i.getId(), i.getName(), Objects.equals(i.getId(), roster.personalId()),
                    roster.allowed(), Math.round(avg * 100.0) / 100.0, rows.size(), own);
        }).sorted(Comparator.comparing(Teacher::myInstructor).reversed()
                .thenComparing(Teacher::instructorName)).toList();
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