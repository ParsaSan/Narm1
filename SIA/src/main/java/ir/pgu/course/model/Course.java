package ir.pgu.course.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "courses")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String title;

    private String englishTitle;

    @Column(length = 1000)
    private String description;

    private Integer units;

    private String type;

    private String instructor;

    private Long instructorId;

    private Boolean isEnrolled = false;

    public Course(Long id, String code, String title, String englishTitle,
                  String description, Integer units, String type,
                  String instructor, Boolean isEnrolled) {
        this.id = id;
        this.code = code;
        this.title = title;
        this.englishTitle = englishTitle;
        this.description = description;
        this.units = units;
        this.type = type;
        this.instructor = instructor;
        this.isEnrolled = isEnrolled;
    }
}