package pt.ua.juryflow.edition;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.ApiIntegrationTest;
import pt.ua.juryflow.user.User;

class EnrolmentIT extends ApiIntegrationTest {

    private static String ids(Long... ids) {
        StringBuilder list = new StringBuilder();
        for (Long id : ids) {
            list.append(list.isEmpty() ? "" : ",").append(id);
        }
        return "{\"studentIds\":[" + list + "]}";
    }

    @Test
    void enrolListAndRemoveStudents() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        User ana = newStudent();
        User rui = newStudent();

        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(ana.getId(), rui.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolled.length()").value(2))
                .andExpect(jsonPath("$.alreadyEnrolled.length()").value(0));

        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id == " + ana.getId() + ")].studentNumber").value(ana.getStudentNumber()));

        mvc.perform(delete("/api/editions/" + edition + "/students/" + ana.getId()).with(as(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(rui.getId()));
        mvc.perform(delete("/api/editions/" + edition + "/students/" + ana.getId()).with(as(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void enrolmentIsIdempotent() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        User ana = newStudent();
        User rui = newStudent();
        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(ana.getId())))
                .andExpect(status().isOk());

        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(ana.getId(), rui.getId(), rui.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolled.length()").value(1))
                .andExpect(jsonPath("$.enrolled[0]").value(rui.getId()))
                .andExpect(jsonPath("$.alreadyEnrolled[0]").value(ana.getId()));
        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void sameStudentCanTakePartInSeveralEditionsWhichStayIsolated() throws Exception {
        String admin = adminToken();
        long course = createCourse(admin);
        long first = createEdition(admin, course, "2024/2025");
        long second = createEdition(admin, course, "2025/2026");
        User ana = newStudent();
        User rui = newStudent();

        mvc.perform(post("/api/editions/" + first + "/students").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content(ids(ana.getId(), rui.getId())));
        mvc.perform(post("/api/editions/" + second + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(ana.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolled.length()").value(1));

        mvc.perform(get("/api/editions/" + first + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/editions/" + second + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void onlyExistingStudentsCanBeEnrolled() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        User professor = newProfessor();

        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(professor.getId())))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(999999L)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/editions/" + edition + "/students").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invalidRequestsAndUnknownEditionsAreRejected() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        mvc.perform(post("/api/editions/" + edition + "/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"studentIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("studentIds"));
        mvc.perform(post("/api/editions/999999/students").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(ids(1L)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/editions/999999/students").with(as(admin))).andExpect(status().isNotFound());
    }

    @Test
    void enrolmentEndpointsAreAdminOnly() throws Exception {
        assertAdminOnly(token -> get("/api/editions/1/students").with(as(token)));
        assertAdminOnly(token -> post("/api/editions/1/students").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(ids(1L)));
        assertAdminOnly(token -> delete("/api/editions/1/students/1").with(as(token)));
    }
}
