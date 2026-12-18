package pt.ua.juryflow.client.common.model;

public record EditionResponse(
        Long id, Long courseId, String courseCode, String courseName, String academicYear) {

    /** "PTDA 2025/2026". */
    public String label() {
        return courseCode + " " + academicYear;
    }
}
