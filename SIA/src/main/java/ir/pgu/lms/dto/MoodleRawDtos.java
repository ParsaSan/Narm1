package ir.pgu.lms.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

public class MoodleRawDtos {

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TokenResponse {
        private String token;
        private String error;
        private String errorcode;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SiteInfoResponse {
        @JsonProperty("userid")
        private Long userId;
        private String username;
        private String firstname;
        private String lastname;
        private String fullname;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UserResponse {
        private Long id;
        private String username;
        private String firstname;
        private String lastname;
        private String email;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ActionEventsResponse {
        private List<EventItem> events;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EventItem {
        private Long id;
        private String name;
        private String description;
        private Long timestart;
        private Long timesort;
        private String modulename;
        private Long instance;
        private CourseItem course;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CourseItem {
        private Long id;
        private String fullname;
        private String shortname;
    }
}