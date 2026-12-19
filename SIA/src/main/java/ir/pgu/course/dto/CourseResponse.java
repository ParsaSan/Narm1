
package ir.pgu.course.dto;

public class CourseResponse {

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
