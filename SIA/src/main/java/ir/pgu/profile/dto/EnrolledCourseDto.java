package ir.pgu.profile.dto;

public class EnrolledCourseDto {

    private final Long courseId;
    private final String title;
    private final String instructorName;
    private final int units;
    private final String membershipStatus;

    // --- فیلدهای جدید (اسپرینت ۴) ---
    private final Long enrollmentId;
    private final String academicStatus;
    private final String term;
    private final String groupNo;
    private final String deliveryMode;
    private final String scheduleText;

    // Constructor قبلی برای حفظ سازگاری
    public EnrolledCourseDto(Long courseId, String title, String instructorName,
                             int units, String membershipStatus) {
        this(courseId, title, instructorName, units, membershipStatus,
                null, null, null, null, null, null);
    }

    // Constructor جدید
    public EnrolledCourseDto(Long courseId, String title, String instructorName,
                             int units, String membershipStatus,
                             Long enrollmentId, String academicStatus,
                             String term, String groupNo,
                             String deliveryMode, String scheduleText) {
        this.courseId = courseId;
        this.title = title;
        this.instructorName = instructorName;
        this.units = units;
        this.membershipStatus = membershipStatus;
        this.enrollmentId = enrollmentId;
        this.academicStatus = academicStatus;
        this.term = term;
        this.groupNo = groupNo;
        this.deliveryMode = deliveryMode;
        this.scheduleText = scheduleText;
    }

    public Long getCourseId() { return courseId; }
    public String getTitle() { return title; }
    public String getInstructorName() { return instructorName; }
    public int getUnits() { return units; }
    public String getMembershipStatus() { return membershipStatus; }
    public Long getEnrollmentId() { return enrollmentId; }
    public String getAcademicStatus() { return academicStatus; }
    public String getTerm() { return term; }
    public String getGroupNo() { return groupNo; }
    public String getDeliveryMode() { return deliveryMode; }
    public String getScheduleText() { return scheduleText; }
}