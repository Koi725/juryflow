package pt.ua.juryflow.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.criterion.dto.CriterionRequest;
import pt.ua.juryflow.edition.dto.CourseRequest;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.edition.dto.EnrolRequest;
import pt.ua.juryflow.milestone.dto.MilestoneRequest;
import pt.ua.juryflow.user.dto.ChangePasswordRequest;
import pt.ua.juryflow.user.dto.RegisterStudentRequest;

/** Bean Validation rules on the request DTOs, without a Spring context. */
class RequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private <T> Set<String> invalidFields(T request) {
        return validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void registerStudent() {
        assertThat(invalidFields(new RegisterStudentRequest("ana.silva", "password1", "Ana", "ana@ua.pt", "100001"))).isEmpty();
        assertThat(invalidFields(new RegisterStudentRequest("a", "short", "", "bad", "1 2")))
                .containsExactlyInAnyOrder("username", "password", "fullName", "email", "studentNumber");
        assertThat(invalidFields(new RegisterStudentRequest("ana", "x".repeat(73), "Ana", "ana@ua.pt", "1")))
                .containsExactly("password");
        assertThat(invalidFields(new RegisterStudentRequest(null, null, null, null, null))).hasSize(5);
    }

    @Test
    void changePassword() {
        assertThat(invalidFields(new ChangePasswordRequest("old", "long-enough"))).isEmpty();
        assertThat(invalidFields(new ChangePasswordRequest("", "short"))).containsExactlyInAnyOrder("currentPassword", "newPassword");
    }

    @Test
    void courseAndEdition() {
        assertThat(invalidFields(new CourseRequest("PRJ", "Project"))).isEmpty();
        assertThat(invalidFields(new CourseRequest(" ", "x".repeat(201)))).containsExactlyInAnyOrder("code", "name");
        assertThat(invalidFields(new EditionRequest("2025/2026"))).isEmpty();
        assertThat(invalidFields(new EditionRequest("2025-2026"))).containsExactly("academicYear");
        assertThat(invalidFields(new EditionRequest(null))).containsExactly("academicYear");
    }

    @Test
    void enrol() {
        assertThat(invalidFields(new EnrolRequest(List.of(1L)))).isEmpty();
        assertThat(invalidFields(new EnrolRequest(List.of()))).containsExactly("studentIds");
        assertThat(invalidFields(new EnrolRequest(null))).containsExactly("studentIds");
    }

    @Test
    void milestone() {
        Instant deadline = Instant.parse("2026-03-01T00:00:00Z");
        assertThat(invalidFields(new MilestoneRequest("Proposal", null, deadline, null, null))).isEmpty();
        assertThat(invalidFields(new MilestoneRequest("", "d".repeat(2001), null, 0, null)))
                .containsExactlyInAnyOrder("name", "description", "deadline", "position");
    }

    @Test
    void criterion() {
        BigDecimal zero = BigDecimal.ZERO;
        BigDecimal twenty = new BigDecimal("20");
        assertThat(invalidFields(new CriterionRequest("A", new BigDecimal("100"), zero, twenty, null))).isEmpty();
        assertThat(invalidFields(new CriterionRequest("A", new BigDecimal("0.01"), zero, twenty, 1))).isEmpty();
        assertThat(invalidFields(new CriterionRequest("A", zero, zero, twenty, null))).containsExactly("weight");
        assertThat(invalidFields(new CriterionRequest("A", new BigDecimal("100.01"), zero, twenty, null))).containsExactly("weight");
        assertThat(invalidFields(new CriterionRequest("A", new BigDecimal("10.001"), zero, twenty, null))).containsExactly("weight");
        assertThat(invalidFields(new CriterionRequest("A", BigDecimal.TEN, twenty, twenty, null))).containsExactly("scaleRangeValid");
        assertThat(invalidFields(new CriterionRequest("A", BigDecimal.TEN, twenty, zero, null))).containsExactly("scaleRangeValid");
        assertThat(invalidFields(new CriterionRequest("", null, null, null, -1)))
                .containsExactlyInAnyOrder("name", "weight", "scaleMin", "scaleMax", "position");
    }
}
