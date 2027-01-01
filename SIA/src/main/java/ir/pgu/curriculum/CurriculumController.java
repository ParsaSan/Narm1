package ir.pgu.curriculum;

import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class CurriculumController {
    private final CurriculumService service;

    @GetMapping("/api/me/curriculum")
    public CurriculumService.Chart chart(@AuthenticationPrincipal User user,
            @RequestParam(name="selected", defaultValue="") String selected) {
        return service.chart(user, selected);
    }
}
