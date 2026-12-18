package ir.pgu.lms.client;

import ir.pgu.lms.dto.LmsEventDto;
import ir.pgu.lms.dto.LmsProfileDto;

import java.util.List;

public interface LmsClient {
    /**
     * احراز هویت با نام کاربری و رمز سامانه و بازگرداندن توکن wstoken
     */
    String authenticate(String username, String password);

    /**
     * استخراج مشخصات هویتی و ایمیل کاربر
     */
    LmsProfileDto fetchProfile(String token);

    /**
     * دریافت تکالیف و رویدادهای تقویم به همراه مشخصات درس
     */
    List<LmsEventDto> fetchEvents(String token);
}