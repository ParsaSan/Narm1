package ir.pgu.forum.controller;

import ir.pgu.forum.dto.*;
import ir.pgu.forum.service.ForumService;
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
@RequestMapping("/api")
@RequiredArgsConstructor
public class ForumController {

    private final ForumService forumService;

    @GetMapping("/courses/{courseId}/threads")
    public ResponseEntity<PagedResponse<ThreadSummaryResponse>> getCourseThreads(
            @PathVariable Long courseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(forumService.getCourseThreads(courseId, page, size, currentUser));
    }

    @PostMapping("/courses/{courseId}/threads")
    public ResponseEntity<ThreadSummaryResponse> createThread(
            @PathVariable Long courseId,
            @Valid @RequestBody CreateThreadRequest requestBody,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        ThreadSummaryResponse created = forumService.createThread(courseId, requestBody, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/threads/{threadId}")
    public ResponseEntity<ThreadDetailResponse> getThreadDetail(
            @PathVariable Long threadId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(forumService.getThreadDetail(threadId, page, size, currentUser));
    }

    @DeleteMapping("/threads/{threadId}")
    public ResponseEntity<Void> deleteThread(
            @PathVariable Long threadId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        forumService.deleteThread(threadId, currentUser);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/threads/{threadId}/posts")
    public ResponseEntity<PostResponse> createPost(
            @PathVariable Long threadId,
            @Valid @RequestBody CreatePostRequest requestBody,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        PostResponse created = forumService.createPost(threadId, requestBody, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(
            @PathVariable Long postId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        forumService.deletePost(postId, null, currentUser);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/threads/{threadId}/posts/{postId}")
    public ResponseEntity<Void> deleteThreadPost(
            @PathVariable Long threadId,
            @PathVariable Long postId,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        forumService.deletePost(postId, threadId, currentUser);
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