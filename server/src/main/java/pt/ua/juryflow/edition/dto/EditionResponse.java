package pt.ua.juryflow.edition.dto;

import pt.ua.juryflow.edition.Edition;

public record EditionResponse(Long id, Long courseId, String courseCode, String courseName, String academicYear) {

    public static EditionResponse from(Edition edition) {
        return new EditionResponse(
                edition.getId(),
                edition.getCourse().getId(),
                edition.getCourse().getCode(),
                edition.getCourse().getName(),
                edition.getAcademicYear());
    }
}
