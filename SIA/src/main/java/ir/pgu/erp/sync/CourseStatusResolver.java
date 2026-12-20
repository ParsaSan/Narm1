package ir.pgu.erp.sync;

import ir.pgu.erp.parser.TermCourseRow;
import ir.pgu.profile.model.AcademicStatus;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static ir.pgu.erp.parser.TextNormalizer.normalize;

/**
 * تعیین وضعیت هر درس فقط از روی «دروس ترمی» ERP.
 * اولویت‌ها:
 *  1) ردیفی در ترم جاری با «وارد نشده»      -> CURRENT (حتی اگر قبلاً افتاده باشد)
 *  2) هر ردیف «پاس»                          -> PASSED
 *  3) فقط «بدون تاثیر در معدل کل» یا «مردود/افتاده» -> FAILED
 *  4) هر متن دیگر                            -> UNKNOWN (هرگز PASSED نمی‌شود)
 *  5) درس در ERP نیست                        -> در نتیجه نمی‌آید (یعنی NONE)
 */
public final class CourseStatusResolver {

    private CourseStatusResolver() {}

    /** ترم جاری = بزرگ‌ترین کد ترم در ردیف‌ها. */
    public static Optional<String> currentTerm(List<TermCourseRow> rows) {
        return rows.stream().map(TermCourseRow::term).max(Comparator.naturalOrder());
    }

    public static Map<String, AcademicStatus> resolveAll(List<TermCourseRow> rows) {
        return currentTerm(rows)
                .map(t -> resolveAll(rows, t))
                .orElseGet(HashMap::new);
    }

    /** کلید نتیجه: کد درس. درسی که در ERP نیست در نقشه نمی‌آید (NONE). */
    public static Map<String, AcademicStatus> resolveAll(List<TermCourseRow> rows, String currentTerm) {
        Map<String, List<TermCourseRow>> byCode = new HashMap<>();
        for (TermCourseRow r : rows) {
            byCode.computeIfAbsent(r.courseCode(), k -> new java.util.ArrayList<>()).add(r);
        }
        Map<String, AcademicStatus> result = new HashMap<>();
        byCode.forEach((code, list) -> result.put(code, resolve(list, currentTerm)));
        return result;
    }

    /** ردیف‌های یک درس (همه‌ی دفعات اخذ). */
    public static AcademicStatus resolve(List<TermCourseRow> courseRows, String currentTerm) {
        // 1) ترم جاری با «وارد نشده»
        for (TermCourseRow r : courseRows) {
            if (r.term().equals(currentTerm) && isNotEntered(r.statusText())) {
                return AcademicStatus.CURRENT;
            }
        }
        // 2) هر «پاس»
        for (TermCourseRow r : courseRows) {
            if (isPassed(r.statusText())) {
                return AcademicStatus.PASSED;
            }
        }
        // 3) فقط «بدون تاثیر» یا «مردود/افتاده»
        boolean allFailLike = !courseRows.isEmpty()
                && courseRows.stream().allMatch(r -> isFailLike(r.statusText()));
        if (allFailLike) {
            return AcademicStatus.FAILED;
        }
        // 4) هر چیز دیگر
        return AcademicStatus.UNKNOWN;
    }

    /** ردیف جدیدترین ترم برای یک درس (برای ذخیره‌ی ترم، گروه و ...). */
    public static TermCourseRow latestRow(List<TermCourseRow> courseRows) {
        return courseRows.stream()
                .max(Comparator.comparing(TermCourseRow::term))
                .orElseThrow();
    }

    // ---- تشخیص متن‌ها (بعد از نرمال‌سازی؛ پسوند «ماده 18» حذف شده) ----

    static boolean isPassed(String raw) {
        return normalize(raw).equals("پاس");
    }

    static boolean isNotEntered(String raw) {
        return normalize(raw).equals("وارد نشده");
    }

    static boolean isFailLike(String raw) {
        String t = normalize(raw);
        return t.contains("بدون تاثیر") || t.contains("بدون تأثیر")
                || t.contains("مردود") || t.contains("افتاده");
    }
}