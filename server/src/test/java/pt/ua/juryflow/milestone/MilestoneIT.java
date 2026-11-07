package pt.ua.juryflow.milestone;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.ApiIntegrationTest;

class MilestoneIT extends ApiIntegrationTest {

    private static String milestone(String name, String deadline, Integer position) {
        return "{\"name\":\"" + name + "\",\"description\":\"About " + name + "\",\"deadline\":\"" + deadline + "\""
                + (position == null ? "" : ",\"position\":" + position) + "}";
    }

    private long create(String admin, long edition, String name, String deadline, Integer position) throws Exception {
        String body = mvc.perform(post("/api/editions/" + edition + "/milestones").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(milestone(name, deadline, position)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void crudWithAutomaticAndExplicitOrder() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        long proposal = create(admin, edition, "Proposal", "2026-03-01T23:59:00Z", null);
        long design = create(admin, edition, "Design", "2026-04-15T23:59:00Z", 2);
        long report = create(admin, edition, "Final report", "2026-06-01T23:59:00Z", null);

        mvc.perform(get("/api/editions/" + edition + "/milestones").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].name").value("Proposal"))
                .andExpect(jsonPath("$[0].position").value(1))
                .andExpect(jsonPath("$[0].description").value("About Proposal"))
                .andExpect(jsonPath("$[0].deadline").value("2026-03-01T23:59:00Z"))
                .andExpect(jsonPath("$[1].id").value(design))
                .andExpect(jsonPath("$[2].id").value(report))
                .andExpect(jsonPath("$[2].position").value(3));

        mvc.perform(put("/api/editions/" + edition + "/milestones/" + proposal).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(milestone("Project proposal", "2026-03-08T23:59:00Z", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Project proposal"))
                .andExpect(jsonPath("$.position").value(1))
                .andExpect(jsonPath("$.deadline").value("2026-03-08T23:59:00Z"));

        mvc.perform(delete("/api/editions/" + edition + "/milestones/" + report).with(as(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/editions/" + edition + "/milestones").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void duplicateNameInTheSameEditionIsAConflictButNotAcrossEditions() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        long other = createEdition(admin);
        long first = create(admin, edition, "Proposal", "2026-03-01T23:59:00Z", null);
        long second = create(admin, edition, "Design", "2026-04-01T23:59:00Z", null);

        mvc.perform(post("/api/editions/" + edition + "/milestones").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(milestone("proposal", "2026-05-01T23:59:00Z", null)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/editions/" + edition + "/milestones/" + second).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(milestone("Proposal", "2026-04-01T23:59:00Z", null)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/editions/" + edition + "/milestones/" + first).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(milestone("Proposal", "2026-03-02T23:59:00Z", null)))
                .andExpect(status().isOk());
        create(admin, other, "Proposal", "2026-03-01T23:59:00Z", null);
    }

    @Test
    void milestonesOfAnotherEditionAreNotReachable() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        long other = createEdition(admin);
        long milestone = create(admin, edition, "Proposal", "2026-03-01T23:59:00Z", null);

        mvc.perform(put("/api/editions/" + other + "/milestones/" + milestone).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(milestone("Hijack", "2026-03-01T23:59:00Z", null)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/editions/" + other + "/milestones/" + milestone).with(as(admin)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/editions/" + other + "/milestones").with(as(admin)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invalidMilestoneReturnsFieldErrors() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        mvc.perform(post("/api/editions/" + edition + "/milestones").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"position\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));
        mvc.perform(post("/api/editions/" + edition + "/milestones").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"deadline\":\"not-a-date\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownEditionOrMilestoneIsNotFound() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        mvc.perform(get("/api/editions/999999/milestones").with(as(admin))).andExpect(status().isNotFound());
        mvc.perform(post("/api/editions/999999/milestones").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(milestone("X", "2026-03-01T23:59:00Z", null)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/editions/" + edition + "/milestones/999999").with(as(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void milestoneEndpointsAreAdminOnly() throws Exception {
        String body = milestone("Authz", "2026-03-01T23:59:00Z", null);
        assertAdminOnly(token -> get("/api/editions/1/milestones").with(as(token)));
        assertAdminOnly(token -> post("/api/editions/1/milestones").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
        assertAdminOnly(token -> put("/api/editions/1/milestones/1").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
        assertAdminOnly(token -> delete("/api/editions/1/milestones/1").with(as(token)));
    }
}
