package ir.pgu.erp.sync;

import ir.pgu.academic.repository.AcademicTermRepository;
import ir.pgu.academic.repository.StudentAcademicSummaryRepository;
import ir.pgu.course.repository.CourseAliasRepository;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.course.model.Course;
import ir.pgu.course.model.CourseAlias;
import ir.pgu.erp.parser.TermCourseRow;
import org.junit.jupiter.api.AfterEach;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;
import ir.pgu.erp.client.ErpClient;
import ir.pgu.instructor.repository.InstructorRepository;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class ErpCourseAliasTest {
    private static final String TITLE = "algorithms";
    private static final String ERP_CODE = "110000002";
    private final CourseRepository courses = mock(CourseRepository.class);
    private final CourseAliasRepository aliases = mock(CourseAliasRepository.class);
    private final Map<String, Course> byCode = new HashMap<>();
    private final Map<String, Course> byTitle = new HashMap<>();
    private final Map<String, Course> byAlias = new HashMap<>();
    private final Course existing = new Course();
    private final TermCourseRow row = mock(TermCourseRow.class);
    private SingleConnectionDataSource db;

    @BeforeEach
    void prepare() {
        existing.setCode("110000001");
        existing.setTitle(TITLE);
        existing.setUnits(3);
        byCode.put(existing.getCode(), existing);
        byTitle.put(TITLE, existing);
        when(row.courseCode()).thenReturn(ERP_CODE);
        when(row.courseName()).thenReturn(TITLE);
    }

    private RealErpSyncService service(TransactionTemplate tx) {
        return new RealErpSyncService(mock(ErpClient.class), tx, courses, aliases,
                mock(InstructorRepository.class), mock(EnrolledCourseRepository.class),
                mock(StudentProfileRepository.class), mock(UserRepository.class),
                mock(AcademicTermRepository.class), mock(StudentAcademicSummaryRepository.class));
    }

    private Course match(RealErpSyncService service) {
        return ReflectionTestUtils.invokeMethod(service, "matchCourse", row, byCode, byAlias, byTitle);
    }

    @Test
    void createsAliasThenReusesItWithoutCreatingAnotherCourse() {
        var service = service(mock(TransactionTemplate.class));
        when(aliases.save(any(CourseAlias.class))).thenAnswer(i -> i.getArgument(0));
        assertSame(existing, match(service));
        var saved = ArgumentCaptor.forClass(CourseAlias.class);
        verify(aliases).save(saved.capture());
        assertEquals(ERP_CODE, saved.getValue().getCode());
        assertSame(existing, saved.getValue().getCourse());
        assertSame(existing, byAlias.get(ERP_CODE));

        // Force the second lookup to rely on the alias alone.
        byTitle.clear();
        byCode.remove(ERP_CODE);
        assertSame(existing, match(service));
        verify(aliases, times(1)).save(any(CourseAlias.class));
        verify(courses, never()).save(any(Course.class));
    }

    @Test
    void rollsBackAliasInsertAndPreservesPreviousRowOnFailure() {
        // Private in-memory H2 database. Never reads the application's datasource.
        db = new SingleConnectionDataSource("jdbc:h2:mem:;MODE=PostgreSQL", "sa", "", true);
        var jdbc = new JdbcTemplate(db);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(db));
        var service = service(tx);
        jdbc.execute("create table course_aliases (code varchar(20) primary key, course_id bigint not null)");
        jdbc.update("insert into course_aliases values (?, ?)", "old", 17L);
        when(aliases.save(any(CourseAlias.class))).thenAnswer(i -> {
            CourseAlias alias = i.getArgument(0);
            assertSame(existing, alias.getCourse());
            jdbc.update("insert into course_aliases values (?, ?)", alias.getCode(), 42L);
            return alias;
        });

        var failure = new IllegalStateException("simulated failure after alias insert");
        var thrown = assertThrows(IllegalStateException.class, () ->
                tx.executeWithoutResult(status -> {
                    match(service);
                    assertEquals(42L, jdbc.queryForObject(
                            "select course_id from course_aliases where code = ?", Long.class, ERP_CODE));
                    throw failure;
                }));
        assertSame(failure, thrown);
        assertEquals(1, jdbc.queryForObject("select count(*) from course_aliases", Integer.class));
        assertEquals(17L, jdbc.queryForObject(
                "select course_id from course_aliases where code = 'old'", Long.class));
    }

    @Test
    void separatesSoftwareCoursesAndCapturesFirstOfficialCode() {
        var service = service(mock(TransactionTemplate.class));
        var second = new Course();
        second.setUnits(3);
        second.setTitle("مهندسی نرم‌افزار");
        byTitle.put(RealErpSyncService.courseTitle(second.getTitle()), second);
        when(courses.save(second)).thenReturn(second);
        var row = new TermCourseRow("test", "TEST2", "تحلیل و طراحی نرم افزار۲", 3, 0, 0, "", "", "");
        Object result = ReflectionTestUtils.invokeMethod(service, "matchCourse", row, byCode, byAlias, byTitle);
        assertSame(second, result);
        assertEquals("TEST2", second.getCode());
        assertEquals("تحلیل و طراحی نرم افزار", RealErpSyncService.courseTitle("تحلیل و طراحی نرم‌افزار"));
        verify(aliases, never()).save(any(CourseAlias.class));
    }

    @Test
    void distinguishesIslamicThoughtLevels() {
        assertEquals(RealErpSyncService.courseTitle("اندیشه اسلامی ۲ (نبوت و امامت)"),
                     RealErpSyncService.courseTitle("اندیشه اسلامی2"));
    }

    @AfterEach
    void closeDatabase() {
        if (db != null) db.destroy();
    }
}
