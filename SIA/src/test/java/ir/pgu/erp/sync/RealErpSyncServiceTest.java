package ir.pgu.erp.sync;

import ir.pgu.academic.repository.AcademicTermRepository;
import ir.pgu.academic.repository.StudentAcademicSummaryRepository;
import ir.pgu.course.repository.CourseAliasRepository;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.erp.client.ErpAuthException;
import ir.pgu.erp.client.ErpClient;
import ir.pgu.erp.client.ErpUnavailableException;
import ir.pgu.erp.client.ErpWorkbook;
import ir.pgu.instructor.repository.InstructorRepository;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class RealErpSyncServiceTest {
    private static final String STUDENT = "1000000001";
    private static final String PASSWORD = "test-only";

    private final User user = mock(User.class);
    private final ErpClient client = mock(ErpClient.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private final CourseRepository courses = mock(CourseRepository.class);
    private final CourseAliasRepository aliases = mock(CourseAliasRepository.class);
    private final InstructorRepository instructors = mock(InstructorRepository.class);
    private final EnrolledCourseRepository enrollments = mock(EnrolledCourseRepository.class);
    private final StudentProfileRepository profiles = mock(StudentProfileRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AcademicTermRepository terms = mock(AcademicTermRepository.class);
    private final StudentAcademicSummaryRepository summaries = mock(StudentAcademicSummaryRepository.class);

    private final RealErpSyncService service = new RealErpSyncService(
            client, tx, courses, aliases, instructors, enrollments, profiles,
            users, terms, summaries);

    @BeforeEach
    void setUp() {
        when(user.getId()).thenReturn(1L);
        when(user.getStudentNumber()).thenReturn(STUDENT);
    }


    @Test
    void shouldPreserveHistoryWhenErpUnavailable() {
        when(client.fetchWorkbook(STUDENT, PASSWORD)).thenThrow(ErpUnavailableException.class);
        assertThrows(ErpUnavailableException.class, () -> service.sync(user, PASSWORD));
        verifyNoPersistence();
    }

    @Test
    void shouldPreserveHistoryWhenAuthFails() {
        when(client.fetchWorkbook(STUDENT, PASSWORD)).thenThrow(ErpAuthException.class);
        assertThrows(ErpAuthException.class, () -> service.sync(user, PASSWORD));
        verifyNoPersistence();
    }

    @Test
    void shouldRejectEmptyWorkbook() {
        String empty = "<html><body><table><tbody></tbody></table></body></html>";
        assertRejected(new ErpWorkbook(empty, empty, empty));
    }

    @Test
    void shouldRejectMalformedWorkbook() {
        String broken = "<html><body><table><tr><td>invalid-row";
        assertRejected(new ErpWorkbook(broken, broken, broken));
    }

    private void assertRejected(ErpWorkbook workbook) {
        when(client.fetchWorkbook(STUDENT, PASSWORD)).thenReturn(workbook);
        RuntimeException error = assertThrows(RuntimeException.class, () -> service.sync(user, PASSWORD));
        verifyNoPersistence();
        // Keep this test independent of the parser package.
        assertEquals("ErpParseException", error.getClass().getSimpleName(), error::toString);
    }

    private void verifyNoPersistence() {
        verify(client).fetchWorkbook(STUDENT, PASSWORD);
        verifyNoInteractions(tx, courses, aliases, instructors, enrollments,
                profiles, users, terms, summaries);
    }
}
