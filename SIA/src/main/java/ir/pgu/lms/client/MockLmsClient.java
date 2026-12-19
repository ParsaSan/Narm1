package ir.pgu.lms.client;

import ir.pgu.lms.dto.LmsEventDto;
import ir.pgu.lms.dto.LmsProfileDto;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@ConditionalOnProperty(name = "lms.mock", havingValue = "true")
public class MockLmsClient implements LmsClient {

    @Override
    public String authenticate(String username, String password) {
        return "mock-token-pgu-123456";
    }

    @Override
    public LmsProfileDto fetchProfile(String token) {
        return LmsProfileDto.builder()
                .moodleUserId(9999L)
                .firstName("دانشجوی")
                .lastName("آزمایشی")
                .studentNumber("401123456")
                .email("student@pgu.ac.ir")
                .build();
    }

    @Override
    public List<LmsEventDto> fetchEvents(String token) {
        return List.of(
                LmsEventDto.builder()
                        .externalId(101L)
                        .title("تمرین فصل اول تحلیل و طراحی نرم‌افزار")
                        .description("نمودار کلاس و توالی را پیوست کنید.")
                        .dueDate(LocalDateTime.now().plusDays(2))
                        .courseId(501L)
                        .courseName("تحلیل و طراحی نرم‌افزار")
                        .courseShortName("SE-01")
                        .build(),
                LmsEventDto.builder()
                        .externalId(102L)
                        .title("کوییز پایگاه داده")
                        .description("آزمون آنلاین کوئری‌های SQL")
                        .dueDate(LocalDateTime.now().plusDays(4))
                        .courseId(502L)
                        .courseName("پایگاه داده")
                        .courseShortName("DB-01")
                        .build()
        );
    }
}