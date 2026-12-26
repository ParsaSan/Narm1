package ir.pgu.lms.client;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashSet;
import java.util.Set;
import org.springframework.web.client.RestClientException;
import ir.pgu.config.LmsProperties;
import ir.pgu.lms.dto.LmsEventDto;
import ir.pgu.lms.dto.LmsProfileDto;
import ir.pgu.lms.dto.MoodleRawDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lms.mock", havingValue = "false", matchIfMissing = true)
public class MoodleWsClient implements LmsClient {

    private final LmsProperties lmsProperties;
    private final RestTemplate restTemplate = new RestTemplate();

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
                log.warn("LMS Auth failed for student {}: {}", username, resBody != null ? resBody.getError() : "empty");
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "نام کاربری یا رمز عبور دانشگاه نادرست است.");
            }
            return resBody.getToken();
        } catch (HttpStatusCodeException e) {
            log.error("LMS HTTP error: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "سامانه LMS دانشگاه در دسترس نیست.");
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error in LMS auth: {}", e.getMessage());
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
            log.warn("Could not retrieve email from moodle: {}", e.getMessage());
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
        String serverUrl = lmsProperties.getBaseUrl().replaceAll("/+$", "") + "/webservice/rest/server.php";
        // ارسال داینامیک تایم‌استمپ از ۷ روز گذشته به بعد
        long timesortFrom = Instant.now().getEpochSecond() - (7 * 86400);

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("wstoken", token);
        params.add("wsfunction", "core_calendar_get_action_events_by_timesort");
        params.add("moodlewsrestformat", "json");
        params.add("timesortfrom", String.valueOf(timesortFrom));

        ActionEventsResponse res = callMoodleApi(serverUrl, params, ActionEventsResponse.class);
        if (res == null || res.getEvents() == null) {
            return Collections.emptyList();
        }

        Set<String> functions = res.getEvents().stream().anyMatch(e -> functionFor(e) != null)
                ? availableFunctions(serverUrl, token) : Set.of();
        List<LmsEventDto> result = new ArrayList<>();
        for (EventItem item : res.getEvents()) {
            LocalDateTime dueDate = null;
            Long eventTime = item.getTimesort() != null ? item.getTimesort() : item.getTimestart();
            if (eventTime != null && eventTime > 0) {
                dueDate = LocalDateTime.ofInstant(Instant.ofEpochSecond(eventTime), ZoneId.systemDefault());
            }

            result.add(LmsEventDto.builder()
                    .externalId(item.getId())
                    .completionConfirmed(confirmed(serverUrl, token, item, functions))
                    .title(item.getName())
                    .description(item.getDescription())
                    .dueDate(dueDate)
                    .courseId(item.getCourse() != null ? item.getCourse().getId() : null)
                    .courseName(item.getCourse() != null ? item.getCourse().getFullname() : null)
                    .courseShortName(item.getCourse() != null ? item.getCourse().getShortname() : null)
                    .build());
        }
        return result;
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

    private Set<String> availableFunctions(String url, String token) {
        Set<String> names = new HashSet<>();
        JsonNode info = optionalResponse(url, parameters(token, "core_webservice_get_site_info"));
        if (info != null) {
            for (JsonNode function : info.path("functions")) names.add(function.path("name").asText());
        }
        return names;
    }

    private JsonNode optionalResponse(String url, MultiValueMap<String, String> params) {
        try {
            JsonNode response = callMoodleApi(url, params, JsonNode.class);
            return response == null || response.has("exception") || response.has("errorcode") ? null : response;
        } catch (RestClientException | ResponseStatusException ex) {
            log.warn("LMS completion check unavailable for {}", params.getFirst("wsfunction"));
            return null;
        }
    }

    private boolean confirmed(String url, String token, EventItem event, Set<String> functions) {
        String function = functionFor(event);
        if (function == null || !functions.contains(function)) return false;
        var params = parameters(token, function);
        // Moodle expects the activity instance, not the calendar event or course module ID.
        params.add(ASSIGN.equals(function) ? "assignid" : "quizid", event.getInstance().toString());
        JsonNode response = optionalResponse(url, params);
        if (response == null) return false;
        if (ASSIGN.equals(function)) {
            JsonNode last = response.path("lastattempt");
            JsonNode submission = last.path(last.path("teamsubmission").isObject() ? "teamsubmission" : "submission");
            return "submitted".equals(submission.path("status").asText());
        }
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
            log.error("LMS service HTTP error: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "سامانه LMS دانشگاه در دسترس نیست.");
        }
    }
}