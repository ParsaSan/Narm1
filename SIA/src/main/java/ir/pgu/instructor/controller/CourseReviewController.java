package ir.pgu.instructor.controller;

import ir.pgu.instructor.dto.CourseReviewsResponse;
import ir.pgu.instructor.dto.ReviewRequest;
import ir.pgu.instructor.dto.ReviewResponse;
import ir.pgu.instructor.service.InstructorReviewService;
import ir.pgu.user.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/courses/{courseId}/reviews")
@RequiredArgsConstructor
public class CourseReviewController {

    private final InstructorReviewService reviewService;

    @GetMapping("/instructors")
    public java.util.List<InstructorReviewService.Teacher> teachers(
            @PathVariable Long courseId, HttpServletRequest request) {
        return reviewService.teachers(courseId, resolveCurrentUser(request));
    }

    @GetMapping
    public ResponseEntity<CourseReviewsResponse> getCourseReviews(
            @PathVariable Long courseId,
            @RequestParam(name = "instructorId", required = false) Long instructorId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(reviewService.getCourseReviews(courseId, currentUser, instructorId));
    }

    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(
            @PathVariable Long courseId,
            @Valid @RequestBody ReviewRequest requestBody,
            @RequestParam(name = "instructorId", required = false) Long instructorId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        ReviewResponse created = reviewService.createReview(courseId, requestBody, currentUser, instructorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping
    public ResponseEntity<ReviewResponse> updateOwnReview(
            @PathVariable Long courseId,
            @Valid @RequestBody ReviewRequest requestBody,
            @RequestParam(name = "instructorId", required = false) Long instructorId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(reviewService.updateOwnReview(courseId, requestBody, currentUser, instructorId));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteOwnReview(
            @PathVariable Long courseId,
            @RequestParam(name = "instructorId", required = false) Long instructorId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        reviewService.deleteOwnReview(courseId, currentUser, instructorId);
        return ResponseEntity.noContent().build();
    }

    private User resolveCurrentUser(HttpServletRequest request) {
        Object attr = request.getAttribute("currentUser");
        if (attr instanceof User user) {
            return user;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User user) {
            return user;
        }
        return null;
    }
}