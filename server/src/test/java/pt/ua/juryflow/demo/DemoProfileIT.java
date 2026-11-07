package pt.ua.juryflow.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pt.ua.juryflow.ApiIntegrationTest;

@ActiveProfiles("demo")
@SpringBootTest(properties = "juryflow.demo.password=demo-pass-1234")
class DemoProfileIT extends ApiIntegrationTest {

    private static final String DEMO_PASSWORD = "demo-pass-1234";

    @Autowired
    private DemoDataSeeder seeder;

    @Test
    void theSeededAccountsCanLogInWithTheDemoPassword() throws Exception {
        for (String username : new String[] {"marta", "carlos", "rui", "sofia", "ana", "bruno"}) {
            login(username, DEMO_PASSWORD);
        }
        mvc.perform(get("/api/me").with(as(login("marta", DEMO_PASSWORD))))
                .andExpect(jsonPath("$.admin").value(true))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
        mvc.perform(get("/api/me").with(as(login("ana", DEMO_PASSWORD))))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.studentNumber").value("000001"));
    }

    @Test
    void oneProjectIsMidWorkflowAndOthersWaitForTheProfessors() throws Exception {
        String ana = login("ana", DEMO_PASSWORD);
        mvc.perform(get("/api/projects/mine").with(as(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].state").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].members.length()").value(3))
                .andExpect(jsonPath("$[0].supervisor.fullName").value("Carlos Mendes"));

        String marta = login("marta", DEMO_PASSWORD);
        mvc.perform(get("/api/projects").with(as(marta)))
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
        mvc.perform(get("/api/projects/supervised").with(as(login("carlos", DEMO_PASSWORD))))
                .andExpect(jsonPath("$[0].project.state").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].awaitingReview").value(1));
    }

    @Test
    void theEditionHasCompleteCriteriaAndAFinalMilestone() throws Exception {
        String marta = login("marta", DEMO_PASSWORD);
        String editions = mvc.perform(get("/api/editions/mine").with(as(login("ana", DEMO_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].academicYear").value("2026/2027"))
                .andReturn().getResponse().getContentAsString();
        int editionId = com.jayway.jsonpath.JsonPath.read(editions, "$[0].id");

        mvc.perform(get("/api/editions/" + editionId + "/criteria").with(as(marta)))
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.criteria.length()").value(4));
        mvc.perform(get("/api/editions/" + editionId + "/milestones").with(as(marta)))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[2].type").value("FINAL"));
    }

    @Test
    void seedingTwiceChangesNothing() throws Exception {
        long before = userRepository.count();

        seeder.run(new DefaultApplicationArguments());

        assertThat(userRepository.count()).isEqualTo(before);
    }
}
