package pt.ua.juryflow.client.admin.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.model.MilestoneResponse;
import pt.ua.juryflow.client.common.model.MilestoneType;

class AdminValidationTest {

    private static CriterionRequest criterion(String name, String weight) {
        return new CriterionRequest(name, new BigDecimal(weight), BigDecimal.ZERO, new BigDecimal("20"), null);
    }

    @Test
    void academicYearFormat() {
        assertThat(AdminValidation.academicYearError("2026/2027")).isNull();
        assertThat(AdminValidation.academicYearError(" 2026/2027 ")).isNull();
        assertThat(AdminValidation.academicYearError("2026-2027")).isEqualTo("Use the format 2027/2028");
        assertThat(AdminValidation.academicYearError("26/27")).isNotNull();
        assertThat(AdminValidation.academicYearError("2026/2028")).isEqualTo("The second year must follow the first");
        assertThat(AdminValidation.academicYearError(null)).isNotNull();
        assertThat(AdminValidation.validateEdition("2026/2027", List.of("2026/2027"))).containsKey("academicYear");
        assertThat(AdminValidation.validateEdition("2026/2027", List.of("2025/2026"))).isEmpty();
    }

    @Test
    void criteriaWeightsMustTotalExactly100() {
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "60"), criterion("Talk", "40")))).isEmpty();
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "33.33"), criterion("Talk", "33.33"), criterion("Code", "33.34")))).isEmpty();
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "60"), criterion("Talk", "39.99"))))
                .containsEntry("criteria", "Weights add up to 99.99, they must add up to 100");
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "60"), criterion("Talk", "41")))).containsKey("criteria");
        assertThat(AdminValidation.validateCriteria(List.of())).containsEntry("criteria", "Add at least one criterion");
    }

    @Test
    void criterionFields() {
        CriterionRequest badScale = new CriterionRequest("Report", new BigDecimal("100"), new BigDecimal("5"), new BigDecimal("5"), null);
        assertThat(AdminValidation.validateCriteria(List.of(badScale))).containsKey("scale-0");
        assertThat(AdminValidation.validateCriteria(List.of(criterion("R", "100")))).containsKey("name-0");
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "0"), criterion("Talk", "100")))).containsKey("weight-0");
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "50.005"), criterion("Talk", "49.995")))).containsKey("weight-0");
        assertThat(AdminValidation.validateCriteria(List.of(criterion("Report", "50"), criterion("report", "50")))).containsKey("name-1");
    }

    @Test
    void courseAndMilestone() {
        assertThat(AdminValidation.validateCourse("PTDA", "Projeto", List.of("OTHER"))).isEmpty();
        assertThat(AdminValidation.validateCourse("ptda", "Projeto", List.of("PTDA"))).containsKey("code");
        assertThat(AdminValidation.validateCourse("", "", List.of())).containsKeys("code", "name");
        MilestoneResponse existing = new MilestoneResponse(1L, 7L, "Final", null, Instant.now(), 1, MilestoneType.FINAL);
        assertThat(AdminValidation.validateMilestone("Midterm", null, Instant.now(), MilestoneType.INTERMEDIATE, List.of(existing))).isEmpty();
        assertThat(AdminValidation.validateMilestone("final", null, Instant.now(), MilestoneType.INTERMEDIATE, List.of(existing))).containsKey("name");
        assertThat(AdminValidation.validateMilestone("Other", null, Instant.now(), MilestoneType.FINAL, List.of(existing))).containsKey("type");
        assertThat(AdminValidation.validateMilestone("Other", null, null, MilestoneType.INTERMEDIATE, List.of())).containsKey("deadline");
        assertThat(AdminValidation.validateMilestone("X", null, Instant.now(), MilestoneType.INTERMEDIATE, List.of())).containsKey("name");
    }

    @Test
    void userForms() {
        RegisterStudentRequest ok = new RegisterStudentRequest("ana.s", "secret123", "Ana", "ana@ua.pt", "98765");
        assertThat(AdminValidation.validateNewStudent(ok, List.of(), List.of())).isEmpty();
        assertThat(AdminValidation.validateNewStudent(ok, List.of("ana.s"), List.of("98765"))).containsKeys("username", "studentNumber");
        RegisterStudentRequest bad = new RegisterStudentRequest("a b", "short", " ", "nope", "12 3");
        assertThat(AdminValidation.validateNewStudent(bad, List.of(), List.of()))
                .containsKeys("username", "password", "fullName", "email", "studentNumber");
        RegisterProfessorRequest prof = new RegisterProfessorRequest("prof_1", "x".repeat(73), "Prof", "p@ua.pt", false);
        assertThat(AdminValidation.validateNewProfessor(prof, List.of())).containsOnlyKeys("password");
        assertThat(AdminValidation.validateNewProfessor(
                new RegisterProfessorRequest("prof_1", "x".repeat(72), "Prof", "p@ua.pt", true), List.of())).isEmpty();
    }
}
