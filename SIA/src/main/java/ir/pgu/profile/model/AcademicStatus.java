package ir.pgu.profile.model;

public enum AcademicStatus {
    PASSED,    // درس گذرانده
    CURRENT,   // درس ترم جاری
    FAILED,    // مردود یا تأییدنشده (ساناز هم همین را اضافه می‌کند)
    UNKNOWN    // متن ناشناس ERP؛ هرگز PASSED نمی‌شود
}