package pt.ua.juryflow.client.admin.model;

import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.model.CourseResponse;
import pt.ua.juryflow.client.common.model.EditionResponse;
import pt.ua.juryflow.client.common.model.UserResponse;

/** Courses, editions and enrolment (admin). Blocking calls: run them in a background task. */
public class EditionAdminService {

    private final ApiClient api;

    public EditionAdminService(ApiClient api) {
        this.api = api;
    }

    public List<CourseResponse> courses() {
        return api.getList("/api/courses", CourseResponse.class);
    }

    public CourseResponse createCourse(CourseRequest request) {
        return api.post("/api/courses", request, CourseResponse.class);
    }

    public CourseResponse updateCourse(long courseId, CourseRequest request) {
        return api.put("/api/courses/" + courseId, request, CourseResponse.class);
    }

    /** Editions of the course, newest year first. */
    public List<EditionResponse> editions(long courseId) {
        return api.getList("/api/courses/" + courseId + "/editions", EditionResponse.class);
    }

    public EditionResponse createEdition(long courseId, EditionRequest request) {
        return api.post("/api/courses/" + courseId + "/editions", request, EditionResponse.class);
    }

    public EditionResponse updateEdition(long editionId, EditionRequest request) {
        return api.put("/api/editions/" + editionId, request, EditionResponse.class);
    }

    /** 409 EDITION_NOT_EMPTY when it has enrolments, projects or submitted files. */
    public void deleteEdition(long editionId) {
        api.delete("/api/editions/" + editionId);
    }

    public List<UserResponse> students(long editionId) {
        return api.getList("/api/editions/" + editionId + "/students", UserResponse.class);
    }

    public EnrolmentResult enrol(long editionId, List<Long> studentIds) {
        return api.post("/api/editions/" + editionId + "/students", new EnrolRequest(studentIds), EnrolmentResult.class);
    }

    public void unenrol(long editionId, long studentId) {
        api.delete("/api/editions/" + editionId + "/students/" + studentId);
    }
}
