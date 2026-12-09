package ir.pgu.report.controller;

import ir.pgu.report.dto.CreateReportRequest;
import ir.pgu.report.dto.ReportResponse;
import ir.pgu.report.dto.ResolveReportRequest;
import ir.pgu.report.model.ReportStatus;
import ir.pgu.report.service.ReportService;
import ir.pgu.user.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping("/reports")
    public ResponseEntity<ReportResponse> createReport(
            @Valid @RequestBody CreateReportRequest requestBody,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        ReportResponse created = reportService.createReport(requestBody, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    @GetMapping("/admin/reports")
    public ResponseEntity<List<ReportResponse>> getReports(
            @RequestParam(required = false) ReportStatus status,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(reportService.getReports(status, currentUser));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    @PatchMapping("/admin/reports/{id}")
    public ResponseEntity<ReportResponse> resolveReport(
            @PathVariable Long id,
            @Valid @RequestBody ResolveReportRequest requestBody,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(reportService.resolveReport(id, requestBody, currentUser));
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