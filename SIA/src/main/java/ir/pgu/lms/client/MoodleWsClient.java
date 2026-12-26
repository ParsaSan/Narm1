package ir.pgu.lms.client;

import com.fasterxml.jackson.databind.JsonNode;
import ir.pgu.config.LmsProperties;
import ir.pgu.lms.dto.LmsEventDto;
import ir.pgu.lms.dto.LmsProfileDto;
import ir.pgu.lms.dto.MoodleRawDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lms.mock", havingValue = "false", matchIfMissing = true)
public class MoodleWsClient implements LmsClient {

    private final LmsProperties lmsProperties;
    private final RestTemplate restTemplate = new RestTemplate();

    private static final long STATUS_BUDGET = TimeUnit.SECONDS.toNanos(5);
    private final RestTemplate statusClient = createStatusClient();

    private static RestTemplate createStatusClient() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(1500);
        return new RestTemplate(factory);
    }

    private record Activity(String function, long cmid) {}

    private record Instance(String function, long id) {}

    private static final String CALENDAR = "core_calendar_get_calendar_events";
    private static final String MODULE = "core_course_get_course_module";

    // One instance per fetch. Keep all request payloads and identifiers out of logs.
    private static final class Diagnostics {
        long deadline;
        int resolved, submissionResponses, quizResponses, timeouts, skipped, errors;
        boolean discovered;
        int missing, matched, recovered;
        final HashMap<Instance, Boolean> confirmations = new HashMap<>();

        String availability(Set<String> functions, String name) {
            if (!discovered) return "unknown";
            return functions.contains(name) ? "advertised" : "missing";
        }

        void report(Set<String> functions, int events, long withId, long confirmed) {
            log.info("LMS sync events={} eventsWithModuleId={} moduleApi={} submissionApi={} quizApi={} "
                            + "resolvedActivities={} submissionResponses={} quizResponses={} confirmedEvents={} "
                            + "timeouts={} skippedAfterDeadline={} errors={} "
                            + "calendarApi={} missingEvents={} matchedMissing={} confirmedMissing={}",
                    events, withId, availability(functions, MODULE), availability(functions, ASSIGN),
                    availability(functions, QUIZ), resolved, submissionResponses, quizResponses,
                    confirmed, timeouts, skipped, errors,
                    availability(functions, CALENDAR), missing, matched, recovered);
        }
    }

    @Override
    public String authenticate(String username, String password) {
        String tokenUrl = lmsProperties.getBaseUrl().replaceAll("/+$", "") + "/login/token.php";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("username", username);
        body.add("password", password);
        body.add("service", lmsProperties.getServiceName());

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<TokenResponse> response = restTemplate.postForEntity(tokenUrl, request, TokenResponse.class);
            TokenResponse resBody = response.getBody();

            if (resBody == null || resBody.getToken() == null) {
                log.warn("LMS authentication failed");
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "نام کاربری یا رمز عبور دانشگاه نادرست است.");
            }
            return resBody.getToken();
        } catch (HttpStatusCodeException e) {
            log.error("LMS HTTP error");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "سامانه LMS دانشگاه در دسترس نیست.");
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error in LMS auth");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "خطا در برقراری ارتباط با سامانه LMS.");
        }
    }

    @Override
    public LmsProfileDto fetchProfile(String token) {
        String serverUrl = lmsProperties.getBaseUrl().replaceAll("/+$", "") + "/webservice/rest/server.php";

        // ۱. دریافت مشخصات اولیه از core_webservice_get_site_info
        MultiValueMap<String, String> siteInfoParams = new LinkedMultiValueMap<>();
        siteInfoParams.add("wstoken", token);
        siteInfoParams.add("wsfunction", "core_webservice_get_site_info");
        siteInfoParams.add("moodlewsrestformat", "json");

        SiteInfoResponse siteInfo = callMoodleApi(serverUrl, siteInfoParams, SiteInfoResponse.class);
        if (siteInfo == null || siteInfo.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "توکن معتبر نیست یا کاربر یافت نشد.");
        }

        // ۲. دریافت ایمیل با core_user_get_users_by_field
        String email = "";
        try {
            MultiValueMap<String, String> userParams = new LinkedMultiValueMap<>();
            userParams.add("wstoken", token);
            userParams.add("wsfunction", "core_user_get_users_by_field");
            userParams.add("moodlewsrestformat", "json");
            userParams.add("field", "id");
            userParams.add("values[0]", String.valueOf(siteInfo.getUserId()));

            UserResponse[] users = callMoodleApi(serverUrl, userParams, UserResponse[].class);
            if (users != null && users.length > 0 && users[0].getEmail() != null) {
                email = users[0].getEmail();
            }
        } catch (Exception e) {
            log.warn("Could not retrieve email from moodle");
        }

        return LmsProfileDto.builder()
                .moodleUserId(siteInfo.getUserId())
                .firstName(siteInfo.getFirstname())
                .lastName(siteInfo.getLastname())
                .studentNumber(siteInfo.getUsername())
                .email(email)
                .build();
    }

    @Override
    public List<LmsEventDto> fetchEvents(String token) {
        return fetchForSync(token, Set.of()).events();
    }

    @Override
    public SyncResult fetchForSync(String token, Set<Long> pendingEventIds) {
        String serverUrl = lmsProperties.getBaseUrl().replaceAll("/+$", "") + "/webservice/rest/server.php";
        // ارسال داینامیک تایم‌استمپ از ۷ روز گذشته به بعد
        long timesortFrom = Instant.now().getEpochSecond() - (7 * 86400);

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("wstoken", token);
        params.add("wsfunction", "core_calendar_get_action_events_by_timesort");
        params.add("moodlewsrestformat", "json");
        params.add("timesortfrom", String.valueOf(timesortFrom));

        Diagnostics stats = new Diagnostics();
        ActionEventsResponse res;
        try {
            res = callMoodleApi(serverUrl, params, ActionEventsResponse.class);
        } catch (RuntimeException ex) {
            stats.errors++;
            stats.report(Set.of(), 0, 0, 0);
            throw ex;
        }
        if (res == null || res.getEvents() == null) {
            stats.errors++;
            stats.report(Set.of(), 0, 0, 0);
            return new SyncResult(List.of(), Set.of());
        }

        // Scope both the budget and cached answers to this user's calendar fetch.
        stats.deadline = System.nanoTime() + STATUS_BUDGET;
        var answers = new HashMap<Activity, Boolean>();
        long withId = res.getEvents().stream().filter(e -> functionFor(e) != null).count();
        var missing = new HashSet<>(pendingEventIds);
        for (EventItem item : res.getEvents()) missing.remove(item.getId());
        stats.missing = missing.size();
        Set<String> functions = withId > 0 || !missing.isEmpty()
                ? availableFunctions(serverUrl, token, stats) : Set.of();
        List<LmsEventDto> result = new ArrayList<>();
        for (EventItem item : res.getEvents()) {
            LocalDateTime dueDate = null;
            Long eventTime = item.getTimesort() != null ? item.getTimesort() : item.getTimestart();
            if (eventTime != null && eventTime > 0) {
                dueDate = LocalDateTime.ofInstant(Instant.ofEpochSecond(eventTime), ZoneId.systemDefault());
            }

            String function = functionFor(item);
            boolean completed = function != null && functions.contains(function) && functions.contains(MODULE)
                    && answers.computeIfAbsent(new Activity(function, item.getInstance()),
                            activity -> confirmed(serverUrl, token, activity, stats));

            result.add(LmsEventDto.builder()
                    .externalId(item.getId())
                    .completionConfirmed(completed)
                    .title(item.getName())
                    .description(item.getDescription())
                    .dueDate(dueDate)
                    .courseId(item.getCourse() != null ? item.getCourse().getId() : null)
                    .courseName(item.getCourse() != null ? item.getCourse().getFullname() : null)
                    .courseShortName(item.getCourse() != null ? item.getCourse().getShortname() : null)
                    .build());
        }
        var recovered = checkMissing(serverUrl, token, missing, functions, stats);
        stats.recovered = recovered.size();
        stats.report(functions, result.size(), withId,
                result.stream().filter(LmsEventDto::isCompletionConfirmed).count());
        return new SyncResult(result, recovered);
    }

    private Set<Long> checkMissing(String url, String token, Set<Long> missing,
                                   Set<String> functions, Diagnostics stats) {
        if (missing.isEmpty() || !functions.contains(CALENDAR)
                || !(functions.contains(ASSIGN) || functions.contains(QUIZ))) return Set.of();

        var confirmed = new HashSet<Long>();
        var ids = new ArrayList<>(missing);
        // Rotate candidates so a slow service doesn't always starve the same older tasks.
        Collections.shuffle(ids);
        final int batchSize = 50;
        for (int start = 0; start < ids.size(); start += batchSize) {
            if (stats.deadline - System.nanoTime() <= 0 || Thread.currentThread().isInterrupted()) {
                stats.skipped += ids.size() - start;
                break;
            }
            var batch = ids.subList(start, Math.min(start + batchSize, ids.size()));
            var params = parameters(token, CALENDAR);
            params.add("options[userevents]", "0");
            params.add("options[siteevents]", "0");
            for (int i = 0; i < batch.size(); i++) {
                params.add("events[eventids][" + i + "]", batch.get(i).toString());
            }
            JsonNode response = optionalResponse(url, params, stats);
            if (response == null || !response.path("events").isArray()) continue;
            for (JsonNode event : response.path("events")) {
                long id = event.path("id").asLong();
                // The legacy calendar API returns the actual activity instance, unlike the action feed.
                long instance = event.path("instance").asLong();
                String function = switch (event.path("modulename").asText()) {
                    case "assign" -> ASSIGN;
                    case "quiz" -> QUIZ;
                    default -> null;
                };
                if (!batch.contains(id) || instance <= 0 || function == null) continue;
                stats.matched++;
                if (functions.contains(function) && checkInstance(url, token, function, instance, stats)) {
                    confirmed.add(id);
                }
            }
        }
        return confirmed;
    }

    private static final String ASSIGN = "mod_assign_get_submission_status";
    private static final String QUIZ = "mod_quiz_get_user_attempts";

    private String functionFor(EventItem event) {
        if (event.getInstance() == null || event.getInstance() <= 0) return null;
        if ("assign".equals(event.getModulename())) return ASSIGN;
        if ("quiz".equals(event.getModulename())) return QUIZ;
        return null;
    }

    private MultiValueMap<String, String> parameters(String token, String function) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("wstoken", token);
        params.add("wsfunction", function);
        params.add("moodlewsrestformat", "json");
        return params;
    }

    private Set<String> availableFunctions(String url, String token, Diagnostics stats) {
        Set<String> names = new HashSet<>();
        JsonNode info = optionalResponse(url, parameters(token, "core_webservice_get_site_info"), stats);
        if (info != null && info.path("functions").isArray()) {
            stats.discovered = true;
            for (JsonNode function : info.path("functions")) names.add(function.path("name").asText());
        }
        return names;
    }

    private JsonNode optionalResponse(String url, MultiValueMap<String, String> params, Diagnostics stats) {
        if (Thread.currentThread().isInterrupted()) return null;
        if (stats.deadline - System.nanoTime() <= 0) {
            stats.skipped++;
            return null;
        }

        // A trickling response can keep resetting the socket read timeout.
        // Bound the caller's wait independently, including DNS and deserialization.
        var request = new FutureTask<>(() -> statusClient.postForObject(url, params, JsonNode.class));
        Thread.startVirtualThread(request);
        try {
            JsonNode response = request.get(stats.deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            if (response == null || response.has("exception") || response.has("errorcode")) {
                stats.errors++;
                return null;
            }
            return response;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (TimeoutException ex) {
            stats.timeouts++;
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof Error error) throw error;
            Throwable cause = org.springframework.core.NestedExceptionUtils.getMostSpecificCause(ex);
            if (cause instanceof SocketTimeoutException) stats.timeouts++;
            else stats.errors++;
        } finally {
            request.cancel(true);
        }
        return null;
    }

    private boolean confirmed(String url, String token, Activity activity, Diagnostics stats) {
        String function = activity.function();
        // Calendar event.instance is course_modules.id. Status APIs need course_modules.instance.
        var lookup = parameters(token, MODULE);
        lookup.add("cmid", Long.toString(activity.cmid()));
        JsonNode module = optionalResponse(url, lookup, stats);
        if (module == null) return false;
        JsonNode cm = module.path("cm");
        long instance = cm.path("instance").asLong();
        String expected = ASSIGN.equals(function) ? "assign" : "quiz";
        if (cm.path("id").asLong() != activity.cmid() || !expected.equals(cm.path("modname").asText())
                || instance <= 0) {
            stats.errors++;
            return false;
        }
        stats.resolved++;
        return checkInstance(url, token, function, instance, stats);
    }

    private boolean checkInstance(String url, String token, String function, long instance, Diagnostics stats) {
        return stats.confirmations.computeIfAbsent(new Instance(function, instance),
                key -> fetchConfirmation(url, token, key.function(), key.id(), stats));
    }

    private boolean fetchConfirmation(String url, String token, String function, long instance, Diagnostics stats) {
        var params = parameters(token, function);
        params.add(ASSIGN.equals(function) ? "assignid" : "quizid", Long.toString(instance));
        JsonNode response = optionalResponse(url, params, stats);
        if (response == null) return false;
        if (ASSIGN.equals(function)) {
            stats.submissionResponses++;
            JsonNode last = response.path("lastattempt");
            JsonNode submission = last.path(last.path("teamsubmission").isObject() ? "teamsubmission" : "submission");
            return "submitted".equals(submission.path("status").asText());
        }
        stats.quizResponses++;
        for (JsonNode attempt : response.path("attempts")) {
            if ("finished".equals(attempt.path("state").asText()) && !attempt.path("preview").asBoolean()) {
                return true;
            }
        }
        return false;
    }

    private <T> T callMoodleApi(String url, MultiValueMap<String, String> body, Class<T> responseType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<T> response = restTemplate.postForEntity(url, request, responseType);
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            log.error("LMS service HTTP error");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "سامانه LMS دانشگاه در دسترس نیست.");
        }
    }
}