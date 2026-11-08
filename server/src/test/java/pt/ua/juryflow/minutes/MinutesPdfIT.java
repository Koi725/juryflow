package pt.ua.juryflow.minutes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.WorkflowIntegrationTest;

class MinutesPdfIT extends WorkflowIntegrationTest {

    private static String textOf(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    @Test
    void theMinutesPdfIsValidAndContainsStudentsGradesJuryAndSignatures() throws Exception {
        Scenario s = scenario(2);
        // different grades inside one group: (16 + 12 + 14) / 3 = 14 and (10 + 20 + 15) / 3 = 15
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});

        byte[] pdf = mvc.perform(get("/api/projects/" + s.projectId + "/minutes.pdf").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("minutes-project-")))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        String text = textOf(pdf);
        for (Person student : s.students) {
            assertThat(text).contains(student.user().getFullName()).contains(student.user().getStudentNumber());
        }
        assertThat(text).contains("Defence minutes", "Room B2.04", "2099-06-18 10:00 UTC");
        assertThat(text).contains(s.supervisor.user().getFullName() + " (supervisor)");
        s.jury.forEach(member -> assertThat(text).contains(member.user().getFullName() + " (jury)"));
        assertThat(text).contains("Final grades").contains("Report quality").contains("Technical solution");
        assertThat(text).containsPattern("Student [0-9a-f]{12}\\s+14\\b").containsPattern("Student [0-9a-f]{12}\\s+15\\b");
        assertThat(text).doesNotContain("DRAFT");
        assertThat(text).contains("______");
    }

    @Test
    void theGeneratedPdfIsA4WithTheTitleOnTopAndTheSignaturesAtTheBottomOfTheLastPage() throws Exception {
        Scenario s = scenario(2);
        toGraded(s, new double[][] {{16, 10}, {12, 20}, {14, 15}});

        byte[] pdf = mvc.perform(get("/api/projects/" + s.projectId + "/minutes.pdf").with(as(s.supervisor.token())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();

        PdfLayout layout = PdfLayout.read(pdf);
        MinutesLayoutAssertions.assertLayout(layout, 3);
        assertThat(layout.first("Final grades").page()).isLessThanOrEqualTo(layout.pages);
    }

    @Test
    void aDraftIsMarkedUntilEveryJuryMemberSubmitted() throws Exception {
        Scenario s = scenario(2);
        toDefended(s);
        submitScores(s.jury.get(0), s.projectId, flatScores(s, 18, 8)).andExpect(status().isOk());

        byte[] pdf = mvc.perform(get("/api/projects/" + s.projectId + "/minutes.pdf").with(as(s.jury.get(1).token())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();

        String text = textOf(pdf);
        assertThat(text).contains("DRAFT");
        assertThat(text).containsPattern("Student [0-9a-f]{12}\\s+18\\b").containsPattern("Student [0-9a-f]{12}\\s+8\\b");
        mvc.perform(get("/api/projects/" + s.projectId + "/minutes").with(as(s.jury.get(1).token())))
                .andExpect(jsonPath("$.official").value(false))
                .andExpect(jsonPath("$.projectState").value("DEFENDED"));
    }

    @Test
    void minutesDoNotExistBeforeTheDefence() throws Exception {
        Scenario s = scenario(2);
        toDefenceScheduled(s);

        assertCode(mvc.perform(get("/api/projects/" + s.projectId + "/minutes").with(as(s.admin))), 409, "MINUTES_NOT_AVAILABLE");
        assertCode(mvc.perform(get("/api/projects/" + s.projectId + "/minutes.pdf").with(as(s.admin))), 409, "MINUTES_NOT_AVAILABLE");
    }

    @Test
    void closingNeedsTheProjectToBeGradedAndTheRightPeople() throws Exception {
        Scenario s = scenario(2);
        toDefended(s);

        assertCode(mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.jury.get(0).token()))),
                409, "ILLEGAL_TRANSITION");
        for (int i = 0; i < 3; i++) {
            submitScores(s.jury.get(i), s.projectId, flatScores(s, 12, 12)).andExpect(status().isOk());
        }
        mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.supervisor.token()))).andExpect(status().isForbidden());
        mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.student(0).token()))).andExpect(status().isForbidden());
        mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectState").value("CLOSED"));
        assertCode(mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.admin))), 409, "ILLEGAL_TRANSITION");
    }
}
