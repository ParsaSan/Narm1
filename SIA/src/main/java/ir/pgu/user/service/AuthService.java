package ir.pgu.user.service;

import ir.pgu.lms.client.LmsClient;
import ir.pgu.lms.dto.LmsProfileDto;
import ir.pgu.lms.model.LmsConnection;
import ir.pgu.lms.repository.LmsConnectionRepository;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.security.AesCryptoUtil;
import ir.pgu.sync.service.SyncService;
import ir.pgu.user.dto.AuthResponse;
import ir.pgu.user.dto.LoginRequest;
import ir.pgu.user.model.AuthSource;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final StudentProfileRepository profileRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LmsClient lmsClient;
    private final LmsConnectionRepository lmsConnectionRepository;
    private final AesCryptoUtil aesCryptoUtil;
    private final SyncService syncService;

    public AuthService(UserRepository userRepository,
                   StudentProfileRepository profileRepository,
                   BCryptPasswordEncoder passwordEncoder,
                   JwtService jwtService,
                   LmsClient lmsClient,
                   LmsConnectionRepository lmsConnectionRepository,
                   AesCryptoUtil aesCryptoUtil,
                   SyncService syncService) {
    this.userRepository = userRepository;
    this.profileRepository = profileRepository;
    this.passwordEncoder = passwordEncoder;
    this.jwtService = jwtService;
    this.lmsClient = lmsClient;
    this.lmsConnectionRepository = lmsConnectionRepository;
    this.aesCryptoUtil = aesCryptoUtil;
    this.syncService = syncService;
}

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String identifier = request.getIdentifier().trim();
        String password = request.getPassword();

        // بررسی اینکه آیا کاربر قبلاً در سیستم وجود دارد یا خیر
        Optional<User> existingUserOpt = userRepository.findByStudentNumber(identifier)
                .or(() -> userRepository.findByPhoneNumber(identifier));

        // ۱. ورود کاربر ادمین با BCrypt
        if (existingUserOpt.isPresent()) {
            User existingUser = existingUserOpt.get();
            if (existingUser.getRole() == Role.ADMIN) {
                return authenticateLocalUser(existingUser, password);
            }
        }

        // ۲. ورود دانشجویان از طریق سامانه LMS دانشگاه (مودل)
        return authenticateLmsUser(identifier, password, existingUserOpt);
    }

    /**
     * احراز هویت ادمین با پایگاه داده داخلی
     */
    private AuthResponse authenticateLocalUser(User user, String rawPassword) {
        if (user.getPassword() == null || !passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "نام کاربری یا رمز عبور اشتباه است.");
        }

        String jwtToken = jwtService.generateToken(user.getId());
        return new AuthResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getStudentNumber(),
                jwtToken,
                user.getRole().name()
        );
    }

    /**
     * احراز هویت دانشجو با مودل + مدیریت قفل تلاش‌های ناموفق
     */
    private AuthResponse authenticateLmsUser(String studentNumber, String password, Optional<User> existingUserOpt) {
        // الف) بررسی قفل ۵ تلاش در ۱۰ دقیقه
        if (existingUserOpt.isPresent()) {
            Optional<LmsConnection> connOpt = lmsConnectionRepository.findByUser(existingUserOpt.get());
            if (connOpt.isPresent() && connOpt.get().isLockedOut()) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "حساب کاربری شما به دلیل ۵ تلاش ناموفق متوالی، به مدت ۱۰ دقیقه قفل شده است."
                );
            }
        }

        String lmsToken;
        try {
            // ب) درخواست لاگین به وب‌سرویس مودل
            lmsToken = lmsClient.authenticate(studentNumber, password);
        } catch (ResponseStatusException e) {
            // ثبت شکست در صورت ۴۰۱ شدن
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED && existingUserOpt.isPresent()) {
                recordLoginFailure(existingUserOpt.get());
            }
            throw e;
        }

        // ج) دریافت پروفایل دانشجو از مودل
        LmsProfileDto profile = lmsClient.fetchProfile(lmsToken);

        // د) ثبت یا به‌روزرسانی اطلاعات دانشجو در جدول users
        User user = existingUserOpt.orElseGet(User::new);
        user.setStudentNumber(studentNumber);
        user.setFirstName(profile.getFirstName());
        user.setLastName(profile.getLastName());
        user.setAuthSource(AuthSource.LMS);
        user.setPassword(null); // رمز دانشجو در دیتابیس ما ذخیره نمی‌شود
        if (user.getRole() == null) {
            user.setRole(Role.STUDENT);
        }
        user = userRepository.save(user);

        // ه) ذخیره توکن رمزنگاری‌شده مودل و ریست کردن شمارنده خطاها
        saveLmsConnection(user, lmsToken, profile.getMoodleUserId());

        // و) صدور توکن دسترسی JWT سیستم خودمان
        String jwtToken = jwtService.generateToken(user.getId());

        log.info("LMS login successful for student: {}", studentNumber);

        // اجرای همگام‌سازی پس‌زمینه (LMS و ERP) با رمز عبور موقت در RAM
        syncService.triggerBackgroundSync(user, password);

        return new AuthResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getStudentNumber(),
                jwtToken,
                user.getRole().name()
        );
    }

    private void recordLoginFailure(User user) {
        LmsConnection connection = lmsConnectionRepository.findByUser(user)
                .orElseGet(() -> LmsConnection.builder().user(user).build());

        connection.recordFailedAttempt();
        lmsConnectionRepository.save(connection);
    }

    private void saveLmsConnection(User user, String rawLmsToken, Long moodleUserId) {
        LmsConnection connection = lmsConnectionRepository.findByUser(user)
                .orElseGet(() -> LmsConnection.builder().user(user).build());

        connection.setMoodleUserId(moodleUserId);
        connection.setEncryptedToken(aesCryptoUtil.encrypt(rawLmsToken));
        connection.resetFailedAttempts();
        connection.setLastSyncedAt(LocalDateTime.now());
        lmsConnectionRepository.save(connection);
    }
}