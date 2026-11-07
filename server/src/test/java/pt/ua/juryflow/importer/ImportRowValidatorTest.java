package pt.ua.juryflow.importer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ImportRowValidatorTest {

    private static ImportRow row(String number, String name, String email, String username) {
        return new ImportRow(2, number, name, email, username);
    }

    @Test
    void validRowHasNoProblems() {
        assertThat(ImportRowValidator.validate(row("100001", "Ana Silva", "ana@ua.pt", "ana.silva"))).isEmpty();
    }

    @Test
    void reportsEveryMissingField() {
        assertThat(ImportRowValidator.validate(row("", "", "", "")))
                .containsExactly(
                        "student_number is required",
                        "full_name is required",
                        "email is required",
                        "username is required");
    }

    @Test
    void rejectsMalformedValues() {
        assertThat(ImportRowValidator.validate(row("12 34", "Ana", "ana@ua.pt", "ana")))
                .containsExactly("student_number must be at most 32 letters or digits");
        assertThat(ImportRowValidator.validate(row("1".repeat(33), "Ana", "ana@ua.pt", "ana")))
                .hasSize(1);
        assertThat(ImportRowValidator.validate(row("1", "N".repeat(201), "ana@ua.pt", "ana")))
                .containsExactly("full_name must be at most 200 characters");
        assertThat(ImportRowValidator.validate(row("1", "Ana", "ana@", "ana")))
                .containsExactly("email is not a valid address");
        assertThat(ImportRowValidator.validate(row("1", "Ana", "a b@ua.pt", "ana")))
                .containsExactly("email is not a valid address");
        assertThat(ImportRowValidator.validate(row("1", "Ana", "ana@ua.pt", "ab")))
                .hasSize(1);
        assertThat(ImportRowValidator.validate(row("1", "Ana", "ana@ua.pt", "has space")))
                .hasSize(1);
        assertThat(ImportRowValidator.validate(row("1", "Ana", "ana@ua.pt", "u".repeat(65)))).hasSize(1);
    }
}
