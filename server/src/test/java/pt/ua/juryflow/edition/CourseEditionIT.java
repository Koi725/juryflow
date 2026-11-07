package pt.ua.juryflow.edition;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.ApiIntegrationTest;

class CourseEditionIT extends ApiIntegrationTest {

    private static String course(String code, String name) {
        return "{\"code\":\"" + code + "\",\"name\":\"" + name + "\"}";
    }

    private static String edition(String year) {
        return "{\"academicYear\":\"" + year + "\"}";
    }

    @Test
    void adminCreatesReadsListsAndUpdatesACourse() throws Exception {
        String admin = adminToken();
        String code = "PRJ" + unique();

        String body = mvc.perform(post("/api/courses").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(" " + code + " ", "Project")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.name").value("Project"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(get("/api/courses/" + id).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(code));
        mvc.perform(get("/api/courses").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").exists());

        mvc.perform(put("/api/courses/" + id).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(code, "Project Renamed")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Project Renamed"));
    }

    @Test
    void duplicateCourseCodeIsAConflictIgnoringCase() throws Exception {
        String admin = adminToken();
        String code = "DUP" + unique();
        mvc.perform(post("/api/courses").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(code, "One")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/courses").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(code.toLowerCase(), "Two")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void updatingToAnotherCoursesCodeIsAConflictButKeepingOwnCodeIsFine() throws Exception {
        String admin = adminToken();
        String first = "UPA" + unique();
        String second = "UPB" + unique();
        mvc.perform(post("/api/courses").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(first, "First")))
                .andExpect(status().isCreated());
        String body = mvc.perform(post("/api/courses").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(second, "Second")))
                .andReturn().getResponse().getContentAsString();
        long secondId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(put("/api/courses/" + secondId).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(first, "Second")))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/courses/" + secondId).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course(second, "Second again")))
                .andExpect(status().isOk());
    }

    @Test
    void invalidCourseReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/courses").with(as(adminToken())).contentType(MediaType.APPLICATION_JSON)
                        .content(course("", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
        mvc.perform(post("/api/courses").with(as(adminToken())).contentType(MediaType.APPLICATION_JSON)
                        .content(course("X".repeat(33), "Too long code")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("code"));
    }

    @Test
    void unknownCourseIsNotFound() throws Exception {
        String admin = adminToken();
        mvc.perform(get("/api/courses/999999").with(as(admin))).andExpect(status().isNotFound());
        mvc.perform(put("/api/courses/999999").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(course("ZZ", "Nope")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/courses/999999/editions").with(as(admin))).andExpect(status().isNotFound());
        mvc.perform(post("/api/courses/999999/editions").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(edition("2025/2026")))
                .andExpect(status().isNotFound());
    }

    @Test
    void editionsAreUniquePerCourseAndAcademicYear() throws Exception {
        String admin = adminToken();
        long courseA = createCourse(admin);
        long courseB = createCourse(admin);

        createEdition(admin, courseA, "2025/2026");
        mvc.perform(post("/api/courses/" + courseA + "/editions").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(edition("2025/2026")))
                .andExpect(status().isConflict());

        // same year in another course, and another year in the same course, are separate editions
        createEdition(admin, courseB, "2025/2026");
        createEdition(admin, courseA, "2026/2027");
    }

    @Test
    void listsOnlyTheEditionsOfThatCourseNewestFirst() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        long other = createCourse(admin);
        createEdition(admin, course, "2024/2025");
        createEdition(admin, course, "2025/2026");
        createEdition(admin, other, "2030/2031");

        mvc.perform(get("/api/courses/" + course + "/editions").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].academicYear").value("2025/2026"))
                .andExpect(jsonPath("$[1].academicYear").value("2024/2025"))
                .andExpect(jsonPath("$[0].courseId").value(course));
    }

    @Test
    void invalidAcademicYearIsRejected() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        for (String year : new String[] {"2025", "2025-2026", "25/26", ""}) {
            mvc.perform(post("/api/courses/" + course + "/editions").with(as(admin))
                            .contentType(MediaType.APPLICATION_JSON).content(edition(year)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("academicYear"));
        }
    }

    @Test
    void getEditionReturnsCourseDetails() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        long edition = createEdition(admin, course, "2025/2026");

        mvc.perform(get("/api/editions/" + edition).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(edition))
                .andExpect(jsonPath("$.courseId").value(course))
                .andExpect(jsonPath("$.academicYear").value("2025/2026"));
        mvc.perform(get("/api/editions/999999").with(as(admin))).andExpect(status().isNotFound());
    }

    @Test
    void everyEndpointIsAdminOnly() throws Exception {
        assertAdminOnly(token -> post("/api/courses").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                .content(course("AUTH", "Auth")));
        assertAdminOnly(token -> get("/api/courses").with(as(token)));
        assertAdminOnly(token -> get("/api/courses/1").with(as(token)));
        assertAdminOnly(token -> put("/api/courses/1").with(as(token)).contentType(MediaType.APPLICATION_JSON)
                .content(course("AUTH", "Auth")));
        assertAdminOnly(token -> get("/api/courses/1/editions").with(as(token)));
        assertAdminOnly(token -> post("/api/courses/1/editions").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(edition("2025/2026")));
        assertAdminOnly(token -> get("/api/editions/1").with(as(token)));
    }
}
