package ir.pgu.erp.parser;

import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ScheduleSessionTest {
    @Test void multipleSessions() {
        var rows = ScheduleSession.parse("** شنبه 08:00 - 10:00 کلاس B8 ** دوشنبه 13:30-15:30 آزمایشگاه 2 **");
        assertEquals(2, rows.size());
        assertEquals(new ScheduleSession("شنبه", LocalTime.of(8,0), LocalTime.of(10,0), "کلاس B8"), rows.get(0));
        assertEquals("آزمایشگاه 2", rows.get(1).place());
    }

    @Test void optionalPlaceAndPersianDigits() {
        var row = ScheduleSession.parse("سه‌شنبه ۹:۰۰ تا ۱۰:۳۰").getFirst();
        assertEquals(new ScheduleSession("سه‌شنبه", LocalTime.of(9,0), LocalTime.of(10,30), ""), row);
    }

    @Test void missingSchedule() {
        assertTrue(ScheduleSession.parse(null).isEmpty());
        assertTrue(ScheduleSession.parse(" ** ").isEmpty());
    }

    @Test void malformedSlotDoesNotLoseValidOne() {
        var rows = ScheduleSession.parse("شنبه 25:00-26:00 ** نامشخص ** یکشنبه 10:00-12:00");
        assertEquals(1, rows.size());
        assertEquals("یکشنبه", rows.getFirst().day());
    }

    @Test void preservesRawText() {
        String text = "شنبه 08:00-10:00 کلاس 2 ** زمان نامشخص";
        var row = new ScheduleRow("14042", "نمونه", "1", "123", "", null, text);
        assertEquals(1, row.sessions().size());
        assertEquals(text, row.scheduleText());
    }
}