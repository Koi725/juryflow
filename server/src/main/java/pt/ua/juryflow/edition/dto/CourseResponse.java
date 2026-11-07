package pt.ua.juryflow.edition.dto;

import pt.ua.juryflow.edition.Course;

public record CourseResponse(Long id, String code, String name) {

    public static CourseResponse from(Course course) {
        return new CourseResponse(course.getId(), course.getCode(), course.getName());
    }
}
