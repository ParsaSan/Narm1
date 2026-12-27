package ir.pgu.dashboard.model;

import ir.pgu.task.dto.TaskResponse;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStats {

    private int currentTerm;
    private int passedUnits;
    private BigDecimal cumulativeGpa;
    private int currentTermUnits;
    private int currentTermCoursesCount;
    private String gpaTrend;
    private List<Double> pastTermGpas;
    private List<TermGrade> termGpas;
    private List<TaskResponse> upcomingTasks;

    public record TermGrade(String termName, BigDecimal gpa) {}
}