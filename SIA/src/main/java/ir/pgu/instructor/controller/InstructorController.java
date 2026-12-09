package ir.pgu.instructor.controller;

import ir.pgu.instructor.dto.InstructorDetailResponse;
import ir.pgu.instructor.dto.InstructorSummaryResponse;
import ir.pgu.instructor.service.InstructorService;
import ir.pgu.user.model.User;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/instructors")
@RequiredArgsConstructor
public class InstructorController {

    private final InstructorService instructorService;

    @GetMapping
    public ResponseEntity<List<InstructorSummaryResponse>> getAll() {
        return ResponseEntity.ok(instructorService.getAllInstructors());
    }

    @GetMapping("/{id}")
    public ResponseEntity<InstructorDetailResponse> getById(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        User currentUser = resolveCurrentUser(request);
        return ResponseEntity.ok(instructorService.getInstructorDetail(id, currentUser));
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
