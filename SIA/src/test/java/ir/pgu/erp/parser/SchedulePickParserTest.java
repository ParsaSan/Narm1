package ir.pgu.erp.parser;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class SchedulePickParserTest {

    private static final Path FILE =
            Path.of("src/test/resources/erp-real/tab-Vahed.html");

    @Test
    void parsesRealSchedule() throws Exception {
        assumeTrue(Files.exists(FILE), "فایل واقعی ERP روی این سیستم نیست");

        List<ScheduleRow> rows = new SchedulePickParser().parse(Files.readString(FILE));

        assertEquals(40, rows.size());
        for (ScheduleRow r : rows) {
            assertTrue(r.term().matches("\\d{5}"), r.term());
            assertTrue(r.offeringCode().matches("\\d{5}"), r.offeringCode());
            assertFalse(r.instructorName().isBlank());
            assertFalse(r.instructorName().contains("("), "پسوند حضوری/مجازی جدا نشده");
        }

        // درس مجازی با برنامه‌ی خالی
        ScheduleRow virtual = rows.stream()
                .filter(r -> r.offeringCode().equals("63599")).findFirst().orElseThrow();
        assertEquals("مجازی", virtual.deliveryMode());
        assertTrue(virtual.scheduleText().isEmpty());

        // درس حضوری
        ScheduleRow inPerson = rows.stream()
                .filter(r -> r.offeringCode().equals("60899")).findFirst().orElseThrow();
        assertEquals("حضوری", inPerson.deliveryMode());
        assertEquals("طراحی الگوریتم ها", inPerson.courseName());
        assertFalse(inPerson.scheduleText().isEmpty());
    }
}