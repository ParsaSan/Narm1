package ir.pgu.config;

import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
@RequiredArgsConstructor
public class AdminInitializer implements CommandLineRunner {

    private static final String OLD_STUDENT_NUMBER = "admin";
    private static final String STUDENT_NUMBER = "9999999999";
    private static final String PASSWORD = "Admin@12345";

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {

        User admin = userRepository.findByStudentNumber(STUDENT_NUMBER)
                .orElse(null);

        if (admin == null) {
            admin = userRepository.findByStudentNumber(OLD_STUDENT_NUMBER)
                    .orElse(null);

            if (admin != null) {
                admin.setStudentNumber(STUDENT_NUMBER);
                admin.setRole(Role.ADMIN);
                userRepository.save(admin);

                System.out.println(">>> Admin account migrated successfully.");
                return;
            }

            admin = new User();
            admin.setFirstName("System");
            admin.setLastName("Administrator");
            admin.setStudentNumber(STUDENT_NUMBER);
            admin.setPassword(passwordEncoder.encode(PASSWORD));
            admin.setRole(Role.ADMIN);

            userRepository.save(admin);

            System.out.println(">>> Admin account created successfully.");
        } else {
            if (admin.getRole() != Role.ADMIN) {
                admin.setRole(Role.ADMIN);
                userRepository.save(admin);
            }

            System.out.println(">>> Admin account already exists.");
        }
    }
}