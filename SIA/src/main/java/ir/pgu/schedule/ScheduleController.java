package ir.pgu.schedule;

import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me")
public class ScheduleController {
    private final WeeklyScheduleService service;

    @GetMapping("/schedule")
    public WeeklyScheduleService.Week schedule(@AuthenticationPrincipal User user) {
        return service.forUser(user);
    }
}
