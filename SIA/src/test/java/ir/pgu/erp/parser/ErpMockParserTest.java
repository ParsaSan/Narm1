package ir.pgu.erp.parser;

import ir.pgu.erp.client.MockErpClient;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ErpMockParserTest {
    @Test
    void parsesThreeDemoTabs() throws Exception {
        var wb = new MockErpClient().fetchWorkbook("demo", "demo");
        var courses = new TermCoursesParser().parse(wb.lectureHtml());
        var schedule = new SchedulePickParser().parse(wb.vahedHtml());
        var summary = new WorkbookSummaryParser().parse(wb.stdTermHtml());
        assertEquals(3, courses.size());
        assertEquals(2, schedule.size());
        assertNotNull(summary);
        assertTrue(courses.stream().anyMatch(c -> "990001001".equals(c.courseCode())));
        assertTrue(schedule.stream().allMatch(s -> "14042".equals(s.term())));
    }
}
