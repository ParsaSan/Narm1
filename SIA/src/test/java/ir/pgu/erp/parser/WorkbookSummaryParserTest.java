package ir.pgu.erp.parser;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class WorkbookSummaryParserTest {

    private static final Path FILE =
            Path.of("src/test/resources/erp-real/tab-StdTerm.html");

    @Test
    void parsesRealTermSummary() throws Exception {
        assumeTrue(Files.exists(FILE), "فایل واقعی ERP روی این سیستم نیست");

        WorkbookSummary s = new WorkbookSummaryParser().parse(Files.readString(FILE));

        assertEquals(6, s.terms().size());
        assertEquals(75, s.totalPassedUnits());
        assertEquals(94, s.totalSelectedUnits());
        assertEquals(new BigDecimal("18.60"), s.cumulativeGpa());

        // مجموع واحد پاس ترم‌ها باید با ردیف «جمع» برابر باشد
        int sumPassed = s.terms().stream().mapToInt(TermSummaryRow::passedUnits).sum();
        assertEquals(s.totalPassedUnits(), sumPassed);

        // ترم جاری: معدل رسمی ندارد
        TermSummaryRow current = s.terms().get(s.terms().size() - 1);
        assertEquals("14051", current.term());
        assertFalse(current.hasOfficialGpa());

        // ترم تابستانی
        assertTrue(s.terms().stream().filter(TermSummaryRow::isSummer)
                .anyMatch(t -> t.term().equals("14043")));
    }
}