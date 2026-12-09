package ir.pgu.forum.service;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.enrollment.EligibleCourseService;
import ir.pgu.forum.dto.*;
import ir.pgu.forum.model.ForumPost;
import ir.pgu.forum.model.ForumThread;
import ir.pgu.forum.repository.ForumPostRepository;
import ir.pgu.forum.repository.ForumThreadRepository;
import ir.pgu.report.service.ContentFilterService;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ForumService {

    private final ForumThreadRepository threadRepository;
    private final ForumPostRepository postRepository;
    private final CourseRepository courseRepository;
    private final EligibleCourseService eligibleCourseService;
    private final ContentFilterService contentFilterService;

    @Transactional(readOnly = true)
    public PagedResponse<ThreadSummaryResponse> getCourseThreads(
            Long courseId, int page, int size, User currentUser
    ) {
        findCourse(courseId);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size));

        Page<ForumThread> threadPage =
                threadRepository.findByCourseIdOrderByCreatedAtDesc(courseId, pageable);

        List<Long> threadIds = threadPage.getContent().stream()
                .map(ForumThread::getId)
                .toList();

        Map<Long, Long> postCounts = new HashMap<>();
        if (!threadIds.isEmpty()) {
            for (Object[] row : postRepository.countByThreadIds(threadIds)) {
                Long id = ((Number) row[0]).longValue();
                long count = ((Number) row[1]).longValue();
                postCounts.put(id, count);
            }
        }

        Page<ThreadSummaryResponse> dtoPage = threadPage.map(thread ->
                toThreadSummary(thread, postCounts.getOrDefault(thread.getId(), 0L), currentUser)
        );

        return PagedResponse.from(dtoPage);
    }

    @Transactional
    public ThreadSummaryResponse createThread(
            Long courseId, CreateThreadRequest request, User currentUser
    ) {
        requireAuthenticated(currentUser);
        Course course = findCourse(courseId);
        requireWriteAccess(currentUser, courseId);
        contentFilterService.validateClean(request.getTitle(), request.getContent());

        ForumThread thread = new ForumThread();
        thread.setCourse(course);
        thread.setAuthor(currentUser);
        thread.setTitle(request.getTitle().trim());
        thread.setContent(request.getContent().trim());

        ForumThread saved = threadRepository.save(thread);
        return toThreadSummary(saved, 0L, currentUser);
    }

    @Transactional(readOnly = true)
    public ThreadDetailResponse getThreadDetail(
            Long threadId, int page, int size, User currentUser
    ) {
        ForumThread thread = findThread(threadId);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size));

        Page<ForumPost> postsPage =
                postRepository.findByThreadIdOrderByCreatedAtAsc(threadId, pageable);

        long totalPosts = postRepository.countByThreadId(threadId);
        Page<PostResponse> postDtoPage = postsPage.map(post -> toPostDto(post, currentUser));

        User author = thread.getAuthor();
        boolean isMine = isOwner(author, currentUser);
        boolean canDelete = isMine || isModerator(currentUser);

        return new ThreadDetailResponse(
                thread.getId(),
                thread.getCourse().getId(),
                thread.getCourse().getTitle(),
                author.getId(),
                formatUserName(author),
                author.getRole() != null ? author.getRole().name() : Role.STUDENT.name(),
                thread.getTitle(),
                thread.getContent(),
                totalPosts,
                isMine,
                canDelete,
                thread.getCreatedAt(),
                thread.getUpdatedAt(),
                PagedResponse.from(postDtoPage)
        );
    }

    @Transactional
    public void deleteThread(Long threadId, User currentUser) {
        requireAuthenticated(currentUser);
        ForumThread thread = findThread(threadId);

        boolean isMine = isOwner(thread.getAuthor(), currentUser);
        if (!isMine && !isModerator(currentUser)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "فقط نویسنده، مسئول یا مدیر می‌توانند این موضوع را حذف کنند."
            );
        }

        postRepository.clearParentReferencesByThreadId(threadId);
        postRepository.deleteAllByThreadId(threadId);
        threadRepository.delete(thread);
    }

    @Transactional
    public PostResponse createPost(
            Long threadId, CreatePostRequest request, User currentUser
    ) {
        requireAuthenticated(currentUser);
        ForumThread thread = findThread(threadId);
        requireWriteAccess(currentUser, thread.getCourse().getId());
        contentFilterService.validateClean(request.getContent());

        ForumPost parentPost = null;
        if (request.getParentPostId() != null) {
            parentPost = postRepository.findWithDetailsById(request.getParentPostId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "پست مرجع برای پاسخ پیدا نشد."
                    ));

            if (!parentPost.getThread().getId().equals(threadId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "پست مرجع متعلق به این موضوع تالار نیست."
                );
            }
        }

        ForumPost post = new ForumPost();
        post.setThread(thread);
        post.setAuthor(currentUser);
        post.setParentPost(parentPost);
        post.setContent(request.getContent().trim());

        ForumPost saved = postRepository.save(post);
        return toPostDto(saved, currentUser);
    }

    @Transactional
    public void deletePost(Long postId, Long expectedThreadId, User currentUser) {
        requireAuthenticated(currentUser);
        ForumPost post = postRepository.findWithDetailsById(postId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "پست موردنظر پیدا نشد."
                ));

        if (expectedThreadId != null && !post.getThread().getId().equals(expectedThreadId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "این پست متعلق به موضوع انتخاب‌شده نیست."
            );
        }

        boolean isMine = isOwner(post.getAuthor(), currentUser);
        if (!isMine && !isModerator(currentUser)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "شما اجازه حذف این پست را ندارید."
            );
        }

        postRepository.clearParentPostReferences(postId);
        postRepository.delete(post);
    }

    private ThreadSummaryResponse toThreadSummary(
            ForumThread thread, long postsCount, User currentUser
    ) {
        User author = thread.getAuthor();
        boolean isMine = isOwner(author, currentUser);
        boolean canDelete = isMine || isModerator(currentUser);

        return new ThreadSummaryResponse(
                thread.getId(),
                thread.getCourse().getId(),
                thread.getCourse().getTitle(),
                author.getId(),
                formatUserName(author),
                author.getRole() != null ? author.getRole().name() : Role.STUDENT.name(),
                thread.getTitle(),
                thread.getContent(),
                postsCount,
                isMine,
                canDelete,
                thread.getCreatedAt(),
                thread.getUpdatedAt()
        );
    }

    private PostResponse toPostDto(ForumPost post, User currentUser) {
        User author = post.getAuthor();
        ForumPost parent = post.getParentPost();

        boolean isMine = isOwner(author, currentUser);
        boolean canDelete = isMine || isModerator(currentUser);

        String parentAuthorName = parent != null ? formatUserName(parent.getAuthor()) : null;
        String parentPreview = parent != null ? buildPreview(parent.getContent()) : null;

        return new PostResponse(
                post.getId(),
                post.getThread().getId(),
                author.getId(),
                formatUserName(author),
                author.getRole() != null ? author.getRole().name() : Role.STUDENT.name(),
                post.getContent(),
                parent != null ? parent.getId() : null,
                parentAuthorName,
                parentPreview,
                isMine,
                canDelete,
                post.getCreatedAt(),
                post.getUpdatedAt()
        );
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "احراز هویت الزامی است.");
        }
    }

    private void requireWriteAccess(User currentUser, Long courseId) {
        if (!eligibleCourseService.canAccess(currentUser, courseId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "برای نوشتن در تالار باید این درس را گذرانده یا اخذ کرده باشید."
            );
        }
    }

    private Course findCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "درس موردنظر پیدا نشد."
                ));
    }

    private ForumThread findThread(Long threadId) {
        return threadRepository.findWithDetailsById(threadId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "موضوع تالار پیدا نشد."
                ));
    }

    private boolean isOwner(User author, User currentUser) {
        return currentUser != null
                && currentUser.getId() != null
                && author != null
                && author.getId().equals(currentUser.getId());
    }

    private boolean isModerator(User currentUser) {
        return currentUser != null
                && (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.STAFF);
    }

    private String formatUserName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName();
        String last = user.getLastName() == null ? "" : user.getLastName();
        String full = (first + " " + last).trim();
        return full.isEmpty() ? user.getStudentNumber() : full;
    }

    private String buildPreview(String content) {
        if (content == null) return null;
        String clean = content.trim();
        return clean.length() <= 80 ? clean : clean.substring(0, 80) + "...";
    }

    private int clampSize(int size) {
        if (size < 1) return 20;
        return Math.min(size, 50);
    }
}