package pt.ua.juryflow.criterion;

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

class CriterionIT extends ApiIntegrationTest {

    private static String criterion(String name, String weight, String min, String max) {
        return "{\"name\":\"" + name + "\",\"weight\":" + weight + ",\"scaleMin\":" + min + ",\"scaleMax\":" + max + "}";
    }

    private long create(String admin, long edition, String name, String weight) throws Exception {
        String body = mvc.perform(post("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion(name, weight, "0", "20")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void crudTracksTheTotalWeight() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        long content = create(admin, edition, "Content", "40");
        create(admin, edition, "Presentation", "30.5");

        mvc.perform(get("/api/editions/" + edition + "/criteria").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criteria.length()").value(2))
                .andExpect(jsonPath("$.criteria[0].name").value("Content"))
                .andExpect(jsonPath("$.criteria[0].position").value(1))
                .andExpect(jsonPath("$.criteria[1].position").value(2))
                .andExpect(jsonPath("$.criteria[1].weight").value(30.5))
                .andExpect(jsonPath("$.criteria[0].scaleMax").value(20))
                .andExpect(jsonPath("$.totalWeight").value(70.5))
                .andExpect(jsonPath("$.complete").value(false));

        mvc.perform(put("/api/editions/" + edition + "/criteria/" + content).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion("Content", "69.5", "0", "10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").value(69.5))
                .andExpect(jsonPath("$.scaleMax").value(10));
        mvc.perform(get("/api/editions/" + edition + "/criteria").with(as(admin)))
                .andExpect(jsonPath("$.totalWeight").value(100))
                .andExpect(jsonPath("$.complete").value(true));

        mvc.perform(delete("/api/editions/" + edition + "/criteria/" + content).with(as(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/editions/" + edition + "/criteria").with(as(admin)))
                .andExpect(jsonPath("$.totalWeight").value(30.5))
                .andExpect(jsonPath("$.complete").value(false));
    }

    @Test
    void weightsCannotExceed100WhenCreatingOrUpdating() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        long first = create(admin, edition, "A", "60");
        long second = create(admin, edition, "B", "40");

        mvc.perform(post("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion("C", "0.01", "0", "20")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/editions/" + edition + "/criteria/" + second).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion("B", "40.01", "0", "20")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(put("/api/editions/" + edition + "/criteria/" + first).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion("A", "60", "0", "20")))
                .andExpect(status().isOk());
    }

    @Test
    void replaceAllRequiresWeightsToAddUpTo100() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        create(admin, edition, "Old", "10");

        String under = "{\"criteria\":[" + criterion("A", "50", "0", "20") + "," + criterion("B", "49.99", "0", "20") + "]}";
        mvc.perform(put("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(under))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("100")));
        mvc.perform(get("/api/editions/" + edition + "/criteria").with(as(admin)))
                .andExpect(jsonPath("$.criteria.length()").value(1))
                .andExpect(jsonPath("$.criteria[0].name").value("Old"));

        String exact = "{\"criteria\":[" + criterion("Content", "60", "0", "20") + "," + criterion("Old", "40", "0", "20") + "]}";
        mvc.perform(put("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(exact))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criteria.length()").value(2))
                .andExpect(jsonPath("$.criteria[0].name").value("Content"))
                .andExpect(jsonPath("$.criteria[1].name").value("Old"))
                .andExpect(jsonPath("$.totalWeight").value(100))
                .andExpect(jsonPath("$.complete").value(true));
    }

    @Test
    void replaceAllRejectsDuplicateNamesAndEmptyLists() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        String duplicates = "{\"criteria\":[" + criterion("A", "50", "0", "20") + "," + criterion("a", "50", "0", "20") + "]}";
        mvc.perform(put("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(duplicates))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"criteria\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateNameIsAConflictWithinAnEditionOnly() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        long other = createEdition(admin);
        create(admin, edition, "Content", "10");

        mvc.perform(post("/api/editions/" + edition + "/criteria").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion("content", "10", "0", "20")))
                .andExpect(status().isConflict());
        create(admin, other, "Content", "10");
    }

    @Test
    void invalidCriterionReturnsFieldErrors() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);

        for (String body : new String[] {
                criterion("", "10", "0", "20"),
                criterion("X", "0", "0", "20"),
                criterion("X", "100.5", "0", "20"),
                criterion("X", "-5", "0", "20"),
                criterion("X", "10.123", "0", "20"),
                criterion("X", "10", "20", "20"),
                criterion("X", "10", "20", "0"),
                "{\"name\":\"X\"}"}) {
            mvc.perform(post("/api/editions/" + edition + "/criteria").with(as(admin))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors").isNotEmpty());
        }
    }

    @Test
    void criteriaOfAnotherEditionAreNotReachable() throws Exception {
        String admin = adminToken();
        long edition = createEdition(admin);
        long other = createEdition(admin);
        long criterion = create(admin, edition, "Content", "10");

        mvc.perform(put("/api/editions/" + other + "/criteria/" + criterion).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(criterion("Content", "10", "0", "20")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/editions/" + other + "/criteria/" + criterion).with(as(admin)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/editions/999999/criteria").with(as(admin))).andExpect(status().isNotFound());
    }

    @Test
    void criteriaEndpointsAreAdminOnly() throws Exception {
        String one = criterion("Authz", "10", "0", "20");
        assertAdminOnly(token -> get("/api/editions/1/criteria").with(as(token)));
        assertAdminOnly(token -> post("/api/editions/1/criteria").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(one));
        assertAdminOnly(token -> put("/api/editions/1/criteria").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"criteria\":[" + criterion("Authz", "100", "0", "20") + "]}"));
        assertAdminOnly(token -> put("/api/editions/1/criteria/1").with(as(token))
                .contentType(MediaType.APPLICATION_JSON).content(one));
        assertAdminOnly(token -> delete("/api/editions/1/criteria/1").with(as(token)));
    }
}
