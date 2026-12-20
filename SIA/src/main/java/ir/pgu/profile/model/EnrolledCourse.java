package ir.pgu.profile.model;

import ir.pgu.course.model.Course;
import jakarta.persistence.*;

@Entity
@Table(name = "profile_enrolled_courses",
       uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "course_id"}))
public class EnrolledCourse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id")
    private StudentProfile student;

    @ManyToOne(optional = false)
    @JoinColumn(name = "course_id")
    private Course course;

    private String membershipStatus;   // «عضو فعال»

    @Enumerated(EnumType.STRING)
    @Column(name = "academic_status")
    private AcademicStatus academicStatus;

    // --- ستون‌های جدید (اسپرینت ۴، همه nullable) ---
    @Column(name = "term", length = 10)
    private String term;               // کد ترم، مثل 14051

    @Column(name = "group_no", length = 20)
    private String groupNo;

    @Column(name = "instructor_name")
    private String instructorName;

    @Column(name = "delivery_mode", length = 20)
    private String deliveryMode;       // حضوری / مجازی

    @Column(name = "schedule_text", columnDefinition = "text")
    private String scheduleText;       // متن خام نرمال‌شده برنامه

    public Long getId() { return id; }
    public StudentProfile getStudent() { return student; }
    public Course getCourse() { return course; }
    public String getMembershipStatus() { return membershipStatus; }
    public AcademicStatus getAcademicStatus() { return academicStatus; }
    public String getTerm() { return term; }
    public String getGroupNo() { return groupNo; }
    public String getInstructorName() { return instructorName; }
    public String getDeliveryMode() { return deliveryMode; }
    public String getScheduleText() { return scheduleText; }

    public void setId(Long id) { this.id = id; }
    public void setStudent(StudentProfile student) { this.student = student; }
    public void setCourse(Course course) { this.course = course; }
    public void setMembershipStatus(String membershipStatus) { this.membershipStatus = membershipStatus; }
    public void setAcademicStatus(AcademicStatus academicStatus) { this.academicStatus = academicStatus; }
    public void setTerm(String term) { this.term = term; }
    public void setGroupNo(String groupNo) { this.groupNo = groupNo; }
    public void setInstructorName(String instructorName) { this.instructorName = instructorName; }
    public void setDeliveryMode(String deliveryMode) { this.deliveryMode = deliveryMode; }
    public void setScheduleText(String scheduleText) { this.scheduleText = scheduleText; }
}