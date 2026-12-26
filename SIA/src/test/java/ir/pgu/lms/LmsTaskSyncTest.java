package ir.pgu.lms;

import com.sun.net.httpserver.HttpServer;
import ir.pgu.config.LmsProperties;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.lms.client.MoodleWsClient;
import ir.pgu.lms.service.LmsTaskSyncService;
import ir.pgu.task.model.*;
import ir.pgu.task.repository.TaskRepository;
import ir.pgu.user.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class LmsTaskSyncTest {
    private final MoodleWsClient client = new MoodleWsClient(new LmsProperties());
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(
            (RestTemplate) ReflectionTestUtils.getField(client, "restTemplate")).build();
    private final MockRestServiceServer status = MockRestServiceServer.bindTo(
            (RestTemplate) ReflectionTestUtils.getField(client, "statusClient")).build();
    private final TaskRepository tasks = mock(TaskRepository.class);
    private final User user = mock(User.class);
    private final LmsTaskSyncService service = new LmsTaskSyncService(client, tasks, mock(CourseRepository.class));

    private void respond(String parameter, String json) {
        var target = parameter.startsWith("core_calendar_get_action") ? server : status;
        target.expect(content().string(containsString(parameter)))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    private void module(int cmid, String type) {
        respond("cmid=" + cmid, """
                {"cm":{"id":%d,"modname":"%s","instance":%d}}
                """.formatted(cmid, type, cmid + 100));
    }

    private void calendar() {
        respond("core_calendar_get_action_events", """
                {"events":[{"id":1,"modulename":"assign","instance":41,"timesort":100},
                           {"id":2,"modulename":"quiz","instance":42,"timesort":100}]}
                """);
        respond("core_webservice_get_site_info", """
                {"functions":[{"name":"core_course_get_course_module"},{"name":"mod_assign_get_submission_status"},{"name":"mod_quiz_get_user_attempts"}]}
                """);
    }

    private Task existing(String id, TaskStatus status) {
        Task task = Task.builder().source(TaskSource.LMS).externalId(id).status(status).build();
        when(tasks.findByUserAndSourceAndExternalId(user, TaskSource.LMS, id)).thenReturn(Optional.of(task));
        return task;
    }

    private void pending(Task... records) {
        when(tasks.findByUserAndSourceAndStatusNot(user, TaskSource.LMS, TaskStatus.DONE))
                .thenReturn(List.of(records));
    }

    private void historyAccess() {
        respond("core_webservice_get_site_info", """
                {"functions":[{"name":"core_calendar_get_calendar_events"},
                             {"name":"mod_assign_get_submission_status"},{"name":"mod_quiz_get_user_attempts"}]}
                """);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void currentAndHistoricalEventsShareOneStatusLookup(CapturedOutput output) {
        Task current = existing("21", TaskStatus.TODO);
        Task old = existing("22", TaskStatus.DOING);
        pending(current, old);
        respond("core_calendar_get_action_events", """
                {"events":[{"id":21,"modulename":"assign","instance":41}]}
                """);
        respond("core_webservice_get_site_info", """
                {"functions":[{"name":"core_course_get_course_module"},{"name":"mod_assign_get_submission_status"},
                              {"name":"core_calendar_get_calendar_events"}]}
                """);
        module(41, "assign");
        respond("assignid=141", """
                {"lastattempt":{"submission":{"status":"submitted"}}}
                """);
        respond("core_calendar_get_calendar_events", """
                {"events":[{"id":22,"modulename":"assign","instance":141}]}
                """);
        assertEquals(2, service.syncUserTasks(user, "fake"));
        assertEquals(TaskStatus.DONE, current.getStatus());
        assertEquals(TaskStatus.DONE, old.getStatus());
        assertTrue(output.getAll().contains("missingEvents=1 matchedMissing=1 confirmedMissing=1"));
        server.verify();
        status.verify();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void submittedTaskMissingFromActionFeedUsesActualInstanceAndKeepsMetadata(CapturedOutput output) {
        Task old = existing("808", TaskStatus.DOING);
        old.setTitle("lexer");
        old.setDescription("private-notes");
        pending(old, existing("invalid", TaskStatus.TODO));
        respond("core_calendar_get_action_events", """
                {"events":[]}
                """);
        historyAccess();
        status.expect(content().string(containsString("core_calendar_get_calendar_events")))
                .andExpect(content().string(containsString("events%5Beventids%5D%5B0%5D=808")))
                .andRespond(withSuccess("""
                        {"events":[{"id":999,"modulename":"assign","instance":77},
                                   {"id":808,"name":"changed","modulename":"assign","instance":54}]}
                        """, MediaType.APPLICATION_JSON));
        respond("assignid=54", """
                {"lastattempt":{"submission":{"status":"submitted"}}}
                """);
        assertEquals(1, service.syncUserTasks(user, "private-token"));
        verify(tasks).save(old);
        assertEquals(TaskStatus.DONE, old.getStatus());
        assertEquals("lexer", old.getTitle());
        assertEquals("private-notes", old.getDescription());
        assertTrue(output.getAll().contains("missingEvents=1 matchedMissing=1 confirmedMissing=1"));
        assertFalse(output.getAll().contains("private-"));
        assertFalse(output.getAll().contains("lexer"));
        server.verify();
        status.verify();
    }

    @Test
    void hiddenDraftAndPreviewStayPendingWhileFinishedQuizIsConfirmed() {
        Task hidden = existing("10", TaskStatus.DOING);
        Task draft = existing("11", TaskStatus.DOING);
        Task preview = existing("12", TaskStatus.TODO);
        Task finished = existing("13", TaskStatus.DOING);
        pending(hidden, draft, preview, finished);
        respond("core_calendar_get_action_events", """
                {"events":[{"id":1,"name":"current"}]}
                """);
        historyAccess();
        respond("core_calendar_get_calendar_events", """
                {"events":[{"id":11,"modulename":"assign","instance":51},
                           {"id":12,"modulename":"quiz","instance":52},
                           {"id":13,"modulename":"quiz","instance":53}]}
                """);
        respond("assignid=51", """
                {"lastattempt":{"submission":{"status":"draft"}}}
                """);
        respond("quizid=52", """
                {"attempts":[{"state":"finished","preview":1}]}
                """);
        respond("quizid=53", """
                {"attempts":[{"state":"finished","preview":0}]}
                """);
        assertEquals(2, service.syncUserTasks(user, "fake"));
        assertEquals(TaskStatus.DOING, hidden.getStatus());
        assertEquals(TaskStatus.DOING, draft.getStatus());
        assertEquals(TaskStatus.TODO, preview.getStatus());
        assertEquals(TaskStatus.DONE, finished.getStatus());
        verify(tasks, times(2)).save(any());
        server.verify();
        status.verify();
    }

    @Test
    void noPermissionForHistoryDoesNotImplyCompletion() {
        Task old = existing("8", TaskStatus.DOING);
        pending(old);
        respond("core_calendar_get_action_events", """
                {"events":[]}
                """);
        respond("core_webservice_get_site_info", """
                {"functions":[{"name":"mod_assign_get_submission_status"}]}
                """);
        assertEquals(0, service.syncUserTasks(user, "fake"));
        assertEquals(TaskStatus.DOING, old.getStatus());
        verify(tasks, never()).save(any());
        server.verify();
        status.verify();
    }

    @Test
    void historicalTimeoutKeepsCurrentSyncAndManualProgress() {
        Task old = existing("8", TaskStatus.DOING);
        pending(old);
        respond("core_calendar_get_action_events", """
                {"events":[{"id":1,"name":"current"}]}
                """);
        historyAccess();
        status.expect(content().string(containsString("core_calendar_get_calendar_events")))
                .andRespond(withException(new SocketTimeoutException()));
        assertEquals(1, service.syncUserTasks(user, "fake"));
        verify(tasks).save(argThat(t -> "1".equals(t.getExternalId())));
        assertEquals(TaskStatus.DOING, old.getStatus());
        server.verify();
        status.verify();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void resolvesCalendarModuleAndReportsOnlyAggregates(CapturedOutput output) {
        respond("core_calendar_get_action_events", """
                {"events":[{"id":1,"name":"private-title","modulename":"assign","instance":41},
                           {"id":2,"modulename":"assign"}]}
                """);
        respond("core_webservice_get_site_info", """
                {"functions":[{"name":"core_course_get_course_module"},{"name":"mod_assign_get_submission_status"}]}
                """);
        module(41, "assign");
        respond("assignid=141", """
                {"lastattempt":{"submission":{"status":"submitted"}}}
                """);
        when(user.getStudentNumber()).thenReturn("private-user");
        Task task = existing("1", TaskStatus.TODO);
        assertEquals(2, service.syncUserTasks(user, "private-token"));
        assertEquals(TaskStatus.DONE, task.getStatus());
        String logs = output.getAll();
        assertTrue(logs.contains("events=2 eventsWithModuleId=1"));
        assertTrue(logs.contains("submissionApi=advertised quizApi=missing"));
        assertTrue(logs.contains("resolvedActivities=1 submissionResponses=1 quizResponses=0 confirmedEvents=1 timeouts=0"));
        assertFalse(logs.contains("private-"));
        server.verify();
        status.verify();
    }

    @Test
    void mismatchedModuleNeverFallsBackToCalendarId() {
        calendar();
        module(41, "quiz");
        module(42, "assign");
        Task task = existing("1", TaskStatus.DOING);
        assertEquals(2, service.syncUserTasks(user, "fake"));
        assertEquals(TaskStatus.DOING, task.getStatus());
        server.verify();
        status.verify();
    }

    @Test
    void checksEachActivityOncePerSyncAndKeepsModuleTypesSeparate() {
        respond("core_calendar_get_action_events", """
                {"events":[{"id":1,"modulename":"assign","instance":41},
                           {"id":2,"modulename":"quiz","instance":41},
                           {"id":3,"modulename":"assign","instance":41},
                           {"id":4,"modulename":"quiz","instance":41}]}
                """);
        respond("core_webservice_get_site_info", """
                {"functions":[{"name":"core_course_get_course_module"},{"name":"mod_assign_get_submission_status"},{"name":"mod_quiz_get_user_attempts"}]}
                """);
        module(41, "assign");
        respond("assignid=141", """
                {"lastattempt":{"submission":{"status":"submitted"}}}
                """);
        module(41, "quiz");
        status.expect(content().string(containsString("quizid=141"))).andRespond(withServiceUnavailable());

        var events = client.fetchEvents("fake");
        assertEquals(List.of(true, false, true, false),
                events.stream().map(event -> event.isCompletionConfirmed()).toList());
        server.verify();
        status.verify();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void stalledAndTricklingResponsesCannotBlockCalendarSync(CapturedOutput output) throws Exception {
        var http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var calls = new CopyOnWriteArrayList<String>();
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            http.setExecutor(workers);
            http.createContext("/", exchange -> {
                try (exchange) {
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, 0);
                    var out = exchange.getResponseBody();
                    if (body.contains("core_calendar")) {
                        out.write("""
                                {"events":[{"id":1,"modulename":"assign","instance":41,"timesort":100},
                                           {"id":2,"modulename":"assign","instance":42,"timesort":200},
                                           {"id":3,"modulename":"assign","instance":43,"timesort":300}]}
                                """.getBytes(StandardCharsets.UTF_8));
                    } else if (body.contains("core_webservice_get_site_info")) {
                        out.write("""
                                {"functions":[{"name":"core_course_get_course_module"},{"name":"mod_assign_get_submission_status"},
                                              {"name":"core_calendar_get_calendar_events"}]}
                                """.getBytes(StandardCharsets.UTF_8));
                    } else if (body.contains("cmid=41") || body.contains("cmid=42")) {
                        int id = body.contains("cmid=41") ? 41 : 42;
                        out.write("""
                                {"cm":{"id":%d,"modname":"assign","instance":%d}}
                                """.formatted(id, id + 100).getBytes(StandardCharsets.UTF_8));
                    } else if (body.contains("assignid=141")) {
                        calls.add("stall");
                        Thread.sleep(10000);
                    } else if (body.contains("assignid=142")) {
                        calls.add("trickle");
                        for (int i = 0; i < 100; i++) {
                            out.write(' ');
                            out.flush();
                            Thread.sleep(100);
                        }
                    } else {
                        calls.add("unexpected");
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            });
            http.start();
            var properties = new LmsProperties();
            properties.setBaseUrl("http://127.0.0.1:" + http.getAddress().getPort());
            var sync = new LmsTaskSyncService(new MoodleWsClient(properties), tasks, mock(CourseRepository.class));
            Task first = existing("1", TaskStatus.DOING);
            Task second = existing("2", TaskStatus.DONE);
            Task last = existing("3", TaskStatus.DOING);
            Task omitted = existing("4", TaskStatus.DOING);
            pending(first, last, omitted);

            try {
                assertTimeoutPreemptively(Duration.ofSeconds(7), () ->
                        assertEquals(3, sync.syncUserTasks(user, "fake")));
                assertEquals(List.of("stall", "trickle"), calls);
                assertTrue(output.getAll().contains("timeouts=2 skippedAfterDeadline=2"));
                assertTrue(output.getAll().contains("missingEvents=1 matchedMissing=0 confirmedMissing=0"));
                assertEquals(TaskStatus.DOING, omitted.getStatus());
                assertEquals(TaskStatus.DOING, first.getStatus());
                assertEquals(TaskStatus.DONE, second.getStatus());
                assertEquals(TaskStatus.DOING, last.getStatus());
                for (Task task : List.of(first, second, last)) {
                    verify(tasks).save(task);
                    assertNotNull(task.getDueDate());
                }
            } finally {
                workers.shutdownNow();
            }
        } finally {
            http.stop(0);
        }
    }

    @Test
    void submissionOutageDoesNotBlockLaterQuizOrResetManualProgress() {
        calendar();
        module(41, "assign");
        status.expect(content().string(containsString("assignid=141")))
                .andRespond(withServiceUnavailable());
        module(42, "quiz");
        respond("quizid=142", """
                {"attempts":[{"state":"finished","preview":0}]}
                """);
        Task assignment = existing("1", TaskStatus.DOING);
        Task quiz = existing("2", TaskStatus.TODO);

        assertEquals(2, service.syncUserTasks(user, "fake"));
        verify(tasks).save(assignment);
        verify(tasks).save(quiz);
        assertEquals(TaskStatus.DOING, assignment.getStatus());
        assertEquals(TaskStatus.DONE, quiz.getStatus());
        server.verify();
        status.verify();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void timeoutsPreserveBothManualStatusesAndStillSaveCalendarUpdates(CapturedOutput output) {
        calendar();
        for (String parameter : new String[]{"assignid=141", "quizid=142"}) {
            if (parameter.startsWith("assign")) module(41, "assign");
            else module(42, "quiz");
            status.expect(content().string(containsString(parameter)))
                    .andRespond(withException(new SocketTimeoutException()));
        }
        Task assignment = existing("1", TaskStatus.DONE);
        Task quiz = existing("2", TaskStatus.DOING);

        assertEquals(2, service.syncUserTasks(user, "fake"));
        verify(tasks).save(assignment);
        verify(tasks).save(quiz);
        assertTrue(output.getOut().contains("timeouts=2"));
        assertNotNull(assignment.getDueDate());
        assertNotNull(quiz.getDueDate());
        assertEquals(TaskStatus.DONE, assignment.getStatus());
        assertEquals(TaskStatus.DOING, quiz.getStatus());
        server.verify();
        status.verify();
    }

    @Test
    void confirmsExistingAssignmentAndNewQuiz() {
        calendar();
        module(41, "assign");
        respond("assignid=141", """
                {"lastattempt":{"submission":{"status":"submitted"}}}
                """);
        module(42, "quiz");
        respond("quizid=142", """
                {"attempts":[{"state":"finished","preview":0}]}
                """);
        Task assignment = existing("1", TaskStatus.TODO);
        assertEquals(2, service.syncUserTasks(user, "fake"));
        assertEquals(TaskStatus.DONE, assignment.getStatus());
        verify(tasks).save(argThat(t -> "2".equals(t.getExternalId()) && t.getStatus() == TaskStatus.DONE));
        server.verify();
        status.verify();
    }

    @Test
    void draftAndDeniedAccessPreserveManualChoices() {
        calendar();
        module(41, "assign");
        respond("assignid=141", """
                {"lastattempt":{"submission":{"status":"draft"}}}
                """);
        module(42, "quiz");
        respond("quizid=142", """
                {"exception":"denied"}
                """);
        Task assignment = existing("1", TaskStatus.DOING);
        Task quiz = existing("2", TaskStatus.DONE);
        service.syncUserTasks(user, "fake");
        assertEquals(TaskStatus.DOING, assignment.getStatus());
        assertEquals(TaskStatus.DONE, quiz.getStatus());
        server.verify();
        status.verify();
    }

    @Test
    void pastDeadlineWithoutPermissionsIsStillTodo() {
        respond("core_calendar_get_action_events", """
                {"events":[{"id":1,"modulename":"quiz","instance":42,"timesort":100}]}
                """);
        respond("core_webservice_get_site_info", "{}");
        service.syncUserTasks(user, "fake");
        verify(tasks).save(argThat(t -> t.getStatus() == TaskStatus.TODO));
        server.verify();
        status.verify();
    }
}
