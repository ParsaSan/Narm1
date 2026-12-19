package ir.pgu.erp.parser;

public record TermCourseRow(
        String term,
        String courseCode,
        String courseName,
        int theoryUnits,
        int practicalUnits,
        int workshopUnits,
        String statusText,
        String acquisitionMethod,
        String acquisitionDate) {

    public int totalUnits() {
        return theoryUnits + practicalUnits + workshopUnits;
    }
}