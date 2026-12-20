package ir.pgu.erp.parser;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class TermCoursesParserTest {

    private static final Path FILE =
            Path.of("src/test/resources/erp-real/term_courses.html");

    @Test
    void parsesRealTermCourses() throws Exception {
        assumeTrue(Files.exists(FILE), "فایل واقعی ERP روی این سیستم نیست");

        List<TermCourseRow> rows =
                new TermCoursesParser().parse(Files.readString(FILE));

        assertFalse(rows.isEmpty());
        for (TermCourseRow r : rows) {
            assertTrue(r.courseCode().matches("\\d{6,9}"), r.courseCode());
            assertFalse(r.statusText().isBlank());
        }

        int passedUnits = rows.stream()
                .filter(r -> r.statusText().equals("پاس"))
                .mapToInt(TermCourseRow::totalUnits)
                .sum();
        // طبق سربرگ همین حساب: «تعداد واحد گذرانده : 75»
        assertEquals(75, passedUnits);
    }
}