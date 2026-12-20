package ir.pgu.erp.sync;

import ir.pgu.erp.parser.TermCourseRow;
import ir.pgu.erp.parser.TermCoursesParser;
import ir.pgu.profile.model.AcademicStatus;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CourseStatusResolverTest {

    private static TermCourseRow row(String term, String code, String status) {
        return new TermCourseRow(term, code, "درس " + code, 3, 0, 0, status, "انتخاب واحد", "1405/01/01");
    }

    private static AcademicStatus of(String code, List<TermCourseRow> rows) {
        return CourseStatusResolver.resolveAll(rows).get(code);
    }

    @Test
    void passedOnce() {
        assertEquals(AcademicStatus.PASSED,
                of("A", List.of(row("14031", "A", "پاس"), row("14051", "B", "وارد نشده"))));
    }

    @Test
    void notEnteredInCurrentTermIsCurrent() {
        assertEquals(AcademicStatus.CURRENT,
                of("A", List.of(row("14051", "A", "وارد نشده"))));
    }

    @Test
    void failedBeforeAndRetakenNowIsCurrent() {
        List<TermCourseRow> rows = List.of(
                row("14031", "A", "بدون تاثیر در معدل کل (ماده 18 در ترم 14032 نمره 5)"),
                row("14051", "A", "وارد نشده"));
        assertEquals(AcademicStatus.CURRENT, of("A", rows));
    }

    @Test
    void ineffectiveThenPassedIsPassed() {
        // مثل «مبانی کامپیوتر»: ابتدا بدون تاثیر، بعد پاس
        List<TermCourseRow> rows = List.of(
                row("14031", "A", "بدون تاثیر در معدل کل (ماده 18 در ترم 14032 نمره 12)"),
                row("14032", "A", "پاس"),
                row("14051", "Z", "وارد نشده"));
        assertEquals(AcademicStatus.PASSED, of("A", rows));
    }

    @Test
    void onlyIneffectiveIsFailed() {
        List<TermCourseRow> rows = List.of(
                row("14031", "A", "بدون تاثیر در معدل کل"),
                row("14051", "Z", "وارد نشده"));
        assertEquals(AcademicStatus.FAILED, of("A", rows));
    }

    @Test
    void explicitFailedText() {
        List<TermCourseRow> rows = List.of(
                row("14041", "A", "مردود"),
                row("14051", "Z", "وارد نشده"));
        assertEquals(AcademicStatus.FAILED, of("A", rows));
    }

    @Test
    void unknownTextIsNeverPassed() {
        List<TermCourseRow> rows = List.of(
                row("14041", "A", "متن ناشناس"),
                row("14051", "Z", "وارد نشده"));
        assertEquals(AcademicStatus.UNKNOWN, of("A", rows));
    }

    @Test
    void notEnteredInOldTermIsUnknownNotFailed() {
        // «وارد نشده» در ترم غیرجاری را حدس نمی‌زنیم
        List<TermCourseRow> rows = List.of(
                row("14041", "A", "وارد نشده"),
                row("14051", "Z", "وارد نشده"));
        assertEquals(AcademicStatus.UNKNOWN, of("A", rows));
    }

    @Test
    void courseNotInErpIsAbsent() {
        Map<String, AcademicStatus> m =
                CourseStatusResolver.resolveAll(List.of(row("14051", "Z", "وارد نشده")));
        assertNull(m.get("NOPE"));
    }

    @Test
    void arabicYeKafAreNormalized() {
        // «وارد نشده» با «ي» عربی
        assertEquals(AcademicStatus.CURRENT,
                of("A", List.of(row("14051", "A", "وارد نشده"))));
    }

    @Test
    void realFile() throws Exception {
        Path f = Path.of("src/test/resources/erp-real/term_courses.html");
        assumeTrue(Files.exists(f), "فایل واقعی ERP روی این سیستم نیست");

        List<TermCourseRow> rows = new TermCoursesParser().parse(Files.readString(f));
        Map<String, AcademicStatus> m = CourseStatusResolver.resolveAll(rows);

        long current = m.values().stream().filter(s -> s == AcademicStatus.CURRENT).count();
        long passed = m.values().stream().filter(s -> s == AcademicStatus.PASSED).count();
        assertEquals(8, current);
        assertEquals(32, passed);
        assertEquals(40, m.size());
    }
}