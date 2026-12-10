package ir.pgu.instructor.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructorSummaryResponse {
    private Long id;
    private String name;
    private String department;
    private double averageRating;
    private long reviewCount;
    private int coursesCount;
}
