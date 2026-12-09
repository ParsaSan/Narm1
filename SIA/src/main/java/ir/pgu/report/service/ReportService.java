package ir.pgu.report.service;

import ir.pgu.forum.model.ForumPost;
import ir.pgu.forum.model.ForumThread;
import ir.pgu.forum.repository.ForumPostRepository;
import ir.pgu.forum.repository.ForumThreadRepository;
import ir.pgu.instructor.model.InstructorReview;
import ir.pgu.instructor.repository.InstructorReviewRepository;
import ir.pgu.report.dto.CreateReportRequest;
import ir.pgu.report.dto.ReportResponse;
import ir.pgu.report.dto.ResolveReportRequest;
import ir.pgu.report.model.Report;
import ir.pgu.report.model.ReportAction;
import ir.pgu.report.model.ReportStatus;
import ir.pgu.report.model.ReportTargetType;
import ir.pgu.report.repository.ReportRepository;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final ForumThreadRepository threadRepository;
    private final ForumPostRepository postRepository;
    private final InstructorReviewRepository reviewRepository;

    @Transactional
    public ReportResponse createReport(CreateReportRequest request, User currentUser) {
        requireAuthenticated(currentUser);
        ensureTargetExists(request.getTargetType(), request.getTargetId());

        boolean duplicatePending = reportRepository.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
                currentUser.getId(),
                request.getTargetType(),
                request.getTargetId(),
                ReportStatus.PENDING
        );
        if (duplicatePending) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "شما قبلاً این محتوا را گزارش کرده‌اید و در انتظار بررسی است."
            );
        }

        Report report = new Report();
        report.setTargetType(request.getTargetType());
        report.setTargetId(request.getTargetId());
        report.setReporter(currentUser);
        report.setReason(request.getReason().trim());
        report.setStatus(ReportStatus.PENDING);

        Report saved = reportRepository.save(report);
        return toDto(saved, currentUser);
    }

    @Transactional(readOnly = true)
    public List<ReportResponse> getReports(ReportStatus status, User currentUser) {
        requireModerator(currentUser);

        List<Report> reports = (status == null)
                ? reportRepository.findAllByOrderByCreatedAtDesc()
                : reportRepository.findByStatusOrderByCreatedAtDesc(status);

        return reports.stream()
                .map(r -> toDto(r, currentUser))
                .toList();
    }

    @Transactional
    public ReportResponse resolveReport(Long reportId, ResolveReportRequest request, User currentUser) {
        requireModerator(currentUser);

        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "گزارش موردنظر پیدا نشد."
                ));

        if (report.getStatus() != ReportStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "این گزارش قبلاً بررسی شده است."
            );
        }

        String note = (request.getNote() == null || request.getNote().isBlank())
                ? null
                : request.getNote().trim();
        LocalDateTime now = LocalDateTime.now();

        if (request.getAction() == ReportAction.DELETE_CONTENT) {
            deleteTargetContent(report.getTargetType(), report.getTargetId());
            report.setStatus(ReportStatus.RESOLVED);

            // بستن سایر گزارش‌های معلقِ مربوط به همین محتوا
            List<Report> otherPending = reportRepository.findByTargetTypeAndTargetIdAndStatus(
                    report.getTargetType(), report.getTargetId(), ReportStatus.PENDING
            );
            for (Report other : otherPending) {
                if (!other.getId().equals(report.getId())) {
                    other.setStatus(ReportStatus.RESOLVED);
                    other.setResolvedBy(currentUser);
                    other.setResolvedAt(now);
                    other.setResolutionNote("محتوا هم‌زمان با گزارش دیگر حذف شد.");
                    reportRepository.save(other);
                }
            }
        } else {
            report.setStatus(ReportStatus.REJECTED);
        }

        report.setResolvedBy(currentUser);
        report.setResolvedAt(now);
        report.setResolutionNote(note);

        Report saved = reportRepository.save(report);
        return toDto(saved, currentUser);
    }

    private void ensureTargetExists(ReportTargetType targetType, Long targetId) {
        boolean exists = switch (targetType) {
            case THREAD -> threadRepository.existsById(targetId);
            case POST -> postRepository.existsById(targetId);
            case REVIEW -> reviewRepository.existsById(targetId);
        };
        if (!exists) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "محتوای موردنظر برای گزارش پیدا نشد."
            );
        }
    }

    private void deleteTargetContent(ReportTargetType targetType, Long targetId) {
        switch (targetType) {
            case THREAD -> {
                if (threadRepository.existsById(targetId)) {
                    postRepository.clearParentReferencesByThreadId(targetId);
                    postRepository.deleteAllByThreadId(targetId);
                    threadRepository.deleteById(targetId);
                }
            }
            case POST -> {
                if (postRepository.existsById(targetId)) {
                    postRepository.clearParentPostReferences(targetId);
                    postRepository.deleteById(targetId);
                }
            }
            case REVIEW -> {
                if (reviewRepository.existsById(targetId)) {
                    reviewRepository.deleteById(targetId);
                }
            }
        }
    }

    private ReportResponse toDto(Report report, User currentUser) {
        TargetInfo targetInfo = resolveTargetInfo(report.getTargetType(), report.getTargetId(), currentUser);

        User reporter = report.getReporter();
        User resolver = report.getResolvedBy();

        return new ReportResponse(
                report.getId(),
                report.getTargetType(),
                report.getTargetId(),
                targetInfo.preview(),
                targetInfo.authorName(),
                targetInfo.exists(),
                reporter.getId(),
                formatUserName(reporter),
                report.getReason(),
                report.getStatus(),
                resolver != null ? formatUserName(resolver) : null,
                report.getResolutionNote(),
                report.getCreatedAt(),
                report.getResolvedAt()
        );
    }

    private TargetInfo resolveTargetInfo(ReportTargetType type, Long id, User currentUser) {
        return switch (type) {
            case THREAD -> {
                ForumThread t = threadRepository.findWithDetailsById(id).orElse(null);
                if (t == null) yield new TargetInfo(false, "(موضوع حذف شده است)", null);
                yield new TargetInfo(true, t.getTitle() + " — " + preview(t.getContent()), formatUserName(t.getAuthor()));
            }
            case POST -> {
                ForumPost p = postRepository.findWithDetailsById(id).orElse(null);
                if (p == null) yield new TargetInfo(false, "(پست حذف شده است)", null);
                yield new TargetInfo(true, preview(p.getContent()), formatUserName(p.getAuthor()));
            }
            case REVIEW -> {
                InstructorReview r = reviewRepository.findById(id).orElse(null);
                if (r == null) yield new TargetInfo(false, "(نظر حذف شده است)", null);
                boolean isAdmin = currentUser != null && currentUser.getRole() == Role.ADMIN;
                String author = isAdmin ? formatUserName(r.getUser()) : null;
                String text = "امتیاز " + r.getRating() + (r.getComment() != null ? " — " + preview(r.getComment()) : "");
                yield new TargetInfo(true, text, author);
            }
        };
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "احراز هویت الزامی است.");
        }
    }

    private void requireModerator(User currentUser) {
        requireAuthenticated(currentUser);
        if (currentUser.getRole() != Role.ADMIN && currentUser.getRole() != Role.STAFF) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "فقط مسئول (STAFF) یا مدیر (ADMIN) به مدیریت گزارش‌ها دسترسی دارد."
            );
        }
    }

    private String formatUserName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName();
        String last = user.getLastName() == null ? "" : user.getLastName();
        String full = (first + " " + last).trim();
        return full.isEmpty() ? user.getStudentNumber() : full;
    }

    private String preview(String text) {
        if (text == null) return "";
        String clean = text.trim();
        return clean.length() <= 120 ? clean : clean.substring(0, 120) + "...";
    }

    private record TargetInfo(boolean exists, String preview, String authorName) {}
}