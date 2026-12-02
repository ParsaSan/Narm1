package ir.pgu.config;

import ir.pgu.enrollment.EnrollmentSyncService;
import ir.pgu.profile.model.StudentProfile;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** کاربر تست سوم؛ فقط برای توسعه و ارائه. */
@Component
@Order(2)
@Profile("!prod")
@RequiredArgsConstructor
public class ThirdUserInitializer implements CommandLineRunner {

    private static final String STUDENT_NUMBER = "4040711355";
    private static final String NATIONAL_ID = "1234567890";   // رمز ورود

    private final UserRepository userRepository;
    private final StudentProfileRepository profileRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final EnrollmentSyncService enrollmentSyncService;

    @Override
    @Transactional
    public void run(String... args) {
        User user = userRepository.findByStudentNumber(STUDENT_NUMBER).orElse(null);
        if (user == null) {
            user = new User();
            user.setFirstName("علی");
            user.setLastName("کریمی");
            user.setStudentNumber(STUDENT_NUMBER);
            user.setPassword(passwordEncoder.encode(NATIONAL_ID));
            user = userRepository.save(user);
        }

        final User savedUser = user;
        profileRepository.findByUserId(savedUser.getId()).orElseGet(() -> {
            StudentProfile p = new StudentProfile();
            p.setUser(savedUser);
            p.setStudentType("روزانه");
            p.setMajor("مهندسی کامپیوتر - نرم‌افزار");
            p.setUniversityEmail(STUDENT_NUMBER + "@student.pgu.ac.ir");
            p.setEntryYear(1404);
            p.setGpa(17.2);
            p.setEducationStatus("مشغول به تحصیل (ترم ۴)");
            return profileRepository.save(p);
        });

        enrollmentSyncService.syncStudent(STUDENT_NUMBER);

        System.out.println(">>> کاربر تست سوم (" + STUDENT_NUMBER + ") آماده است.");
    }
}