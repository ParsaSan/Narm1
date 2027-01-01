
package ir.pgu.course.dto;

import ir.pgu.course.model.Course;
import ir.pgu.profile.model.EnrolledCourse;
import ir.pgu.enrollment.EligibleCourseService;

public class CourseResponse {
    public static CourseResponse forStudent(Course c, EnrolledCourse e) {
        String status = e == null ? "NOT_TAKEN" :
                e.getAcademicStatus() == null ? "UNKNOWN" : e.getAcademicStatus().name();
        boolean allowed = e != null && e.getAcademicStatus() != null
                && EligibleCourseService.ELIGIBLE.contains(e.getAcademicStatus());
        return new CourseResponse(c.getId(), allowed ? c.getCode() : null,
                c.getTitle(), c.getEnglishTitle(), c.getDescription(), c.getUnits(), c.getType(),
                allowed ? e.getInstructorName() : null, allowed, true, null, status,
                allowed ? e.getTerm() : null, allowed ? e.getGroupNo() : null,
                allowed ? e.getDeliveryMode() : null, allowed ? e.getScheduleText() : null);
    }

    public boolean isCanContribute() { return enrolled; }


    private final Long id;
    private final String code;
    private final String title;
    private final String englishTitle;
    private final String description;
    private final Integer units;
    private final String type;
    private final String instructor;
    private final boolean enrolled;
    private final boolean accessible;
    private final String lockedReason;
    private final String academicStatus;
    private final String term;
    private final String groupNo;
    private final String deliveryMode;
    private final String scheduleText;

    // Constructor قبلی برای حفظ سازگاری
    public CourseResponse(Long id, String code, String title,
                          String englishTitle, String description,
                          Integer units, String type, String instructor,
                          boolean enrolled) {

        this(id, code, title, englishTitle, description,
                units, type, instructor, enrolled, true, null);
    }

    // Constructor جدید
    // Constructor ۱۱ آرگومانی (حفظ سازگاری)
    public CourseResponse(Long id, String code, String title,
                          String englishTitle, String description,
                          Integer units, String type, String instructor,
                          boolean enrolled, boolean accessible,
                          String lockedReason) {

        this(id, code, title, englishTitle, description,
                units, type, instructor, enrolled, accessible, lockedReason,
                null, null, null, null, null);
    }

    // Constructor کامل
    public CourseResponse(Long id, String code, String title,
                          String englishTitle, String description,
                          Integer units, String type, String instructor,
                          boolean enrolled, boolean accessible,
                          String lockedReason,
                          String academicStatus, String term, String groupNo,
                          String deliveryMode, String scheduleText) {

        this.id = id;
        this.code = code;
        this.title = title;
        this.englishTitle = englishTitle;
        this.description = description;
        this.units = units;
        this.type = type;
        this.instructor = instructor;
        this.enrolled = enrolled;
        this.accessible = accessible;
        this.lockedReason = lockedReason;
        this.academicStatus = academicStatus;
        this.term = term;
        this.groupNo = groupNo;
        this.deliveryMode = deliveryMode;
        this.scheduleText = scheduleText;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public String getEnglishTitle() { return englishTitle; }
    public String getDescription() { return description; }
    public Integer getUnits() { return units; }
    public String getType() { return type; }
    public String getInstructor() { return instructor; }
    public boolean isEnrolled() { return enrolled; }
    public boolean isAccessible() { return accessible; }
    public String getLockedReason() { return lockedReason; }
    public String getAcademicStatus() { return academicStatus; }
    public String getTerm() { return term; }
    public String getGroupNo() { return groupNo; }
    public String getDeliveryMode() { return deliveryMode; }
    public String getScheduleText() { return scheduleText; }
}
