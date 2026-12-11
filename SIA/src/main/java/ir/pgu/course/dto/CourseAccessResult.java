
package ir.pgu.course.dto;

public record CourseAccessResult(
        boolean accessible,
        String lockedReason
) {
}
