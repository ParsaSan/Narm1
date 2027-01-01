package ir.pgu.curriculum;

import ir.pgu.user.model.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class CurriculumTest {
    private final User student = new User();
    private final JdbcTemplate db = new JdbcTemplate(new DriverManagerDataSource(
            "jdbc:h2:mem:chart;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","sa",""));
    private final CurriculumService service = new CurriculumService(db);

    @BeforeEach void setup() throws Exception {
        student.setId(9L);
        student.setRole(Role.STUDENT);
        db.execute("drop all objects");
        db.execute("create table student_profiles(id bigint,user_id bigint)");
        db.execute("insert into student_profiles values(1,9),(2,10)");
        db.execute("create table profile_enrolled_courses(student_id bigint,course_id bigint,academic_status varchar)");
        db.execute("create table courses(id bigint primary key,title varchar,units int)");
        String sql=Files.readString(Path.of("database/sprint5/02-apply.sql"));
        for (String part : sql.substring(sql.indexOf("CREATE TABLE IF NOT EXISTS sia1403_catalog"),
                sql.indexOf("DO $$")).replace("CREATE TEMP TABLE","CREATE TABLE")
                .replace("ON COMMIT DROP","").split(";"))
            if (!part.isBlank()) db.execute(part);
        db.execute("insert into courses select row_number() over(order by ref),title,units from seed5");
        db.execute("insert into sia1403_catalog select s.ref,c.id,c.title,s.family,s.kind from courses c join seed5 s on s.title=c.title");
        for (String name : new String[]{"slots","dependencies"}) {
            int start=sql.indexOf("INSERT INTO sia1403_"+name+" VALUES");
            db.execute(sql.substring(start,sql.indexOf("ON CONFLICT",start)));
        }
    }

    long id(String ref) {
        return db.queryForObject("select course_id from sia1403_catalog where ref=?",Long.class,ref);
    }
    void add(String ref,String status) {
        db.update("insert into profile_enrolled_courses values(1,?,?)",id(ref),status);
    }
    CurriculumService.Chart chart(String... selected) {
        return service.chart(student,String.join(",",selected));
    }
    CurriculumService.Option option(String ref) {
        return chart().courses().stream().filter(o -> o.course().ref().equals(ref)).findFirst().orElseThrow();
    }
    @Test void scopeAndTotals() {
        db.update("insert into profile_enrolled_courses values(2,?,'PASSED')",id("T1-1"));
        assertEquals(143,chart().remainingUnits());
        assertEquals(76,chart().courses().size());
        assertEquals(60,chart().slots().size());
        assertThrows(ResponseStatusException.class,()->service.chart(null,""));
        student.setRole(Role.ADMIN);
        assertThrows(ResponseStatusException.class,()->chart());
    }
    @Test void softwarePrerequisiteMustBePassed() {
        add("T5-4","CURRENT");
        assertFalse(option("T6-5").eligible());
        assertTrue(option("T6-5").reasons().getFirst().contains("تحلیل"));
        assertEquals(3,chart().currentUnits());
        assertEquals(143,chart().remainingUnits());
        db.update("update profile_enrolled_courses set academic_status='PASSED'");
        assertTrue(option("T6-5").eligible());
        assertEquals(140,chart().remainingUnits());
    }
    @Test void simultaneousCorequisite() {
        assertFalse(chart(""+id("T1-2")).selectionValid());
        assertTrue(chart(""+id("T1-2"),""+id("T1-1")).selectionValid());
        assertThrows(ResponseStatusException.class,()->chart("bad"));
    }
    @Test void oneReligionPerTerm() {
        assertFalse(chart(""+id("T1-5-1"),""+id("T3-9-1")).selectionValid());
        add("T3-9-1","CURRENT");
        assertFalse(option("T1-5-1").eligible());
        assertTrue(option("T1-1").eligible());
    }
    @Test void alternativesCannotInflateProgress() {
        add("T1-5-1","PASSED");
        assertTrue(option("T1-5-2").eligible());
        add("T1-5-2","PASSED");
        assertFalse(option("T1-5-3").eligible());
        add("T1-5-3","PASSED");
        add("G1","PASSED");
        assertEquals(4,chart().passedUnits());
        assertEquals(2,chart().warnings().stream().filter(w -> w.contains("محاسبه نشد")).count());
    }
    @Test void minimumUnits() {
        add("T4-4","PASSED");
        assertTrue(option("T6-7").reasons().getFirst().contains("80"));
        assertTrue(option("T7-4").reasons().getFirst().contains("100"));
    }
    @Test void unmappedElectivesRemainOutstanding() {
        db.update("insert into profile_enrolled_courses select 1,id,'PASSED' from courses");
        assertEquals(133,chart().passedUnits());
        assertEquals(10,chart().remainingUnits());
        assertEquals(10,chart().unmappedUnits());
        assertEquals(93.01,chart().progressPercent());
    }
}
