package ir.pgu.sync.controller;

import ir.pgu.sync.dto.ErpSyncRequest;
import ir.pgu.sync.dto.SyncStatusDto;
import ir.pgu.sync.service.SyncService;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class SyncController {

    private final SyncService syncService;
    private final UserRepository userRepository;

    @GetMapping("/status")
    public ResponseEntity<SyncStatusDto> getSyncStatus() {
        User currentUser = getCurrentUser();
        return ResponseEntity.ok(syncService.getStatus(currentUser.getId()));
    }

    @PostMapping("/lms")
    public ResponseEntity<Void> triggerLmsSync() {
        User currentUser = getCurrentUser();
        syncService.syncLms(currentUser);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/erp")
    public ResponseEntity<Void> triggerErpSync(@Valid @RequestBody ErpSyncRequest request) {
        User currentUser = getCurrentUser();
        syncService.syncErp(currentUser, request.getPassword());
        return ResponseEntity.accepted().build();
    }

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "کاربر احراز هویت نشده است.");
        }
        String principal = auth.getName();
        return userRepository.findByStudentNumber(principal)
                .or(() -> {
                    try {
                        return userRepository.findById(Long.valueOf(principal));
                    } catch (NumberFormatException e) {
                        return java.util.Optional.empty();
                    }
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "کاربر یافت نشد."));
    }
}