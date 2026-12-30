package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AdminChangeTest {

    private static final Instant AT = Instant.parse("2026-12-30T10:00:00Z");

    private static AdminChange valid() {
        return AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "USER", 5L, "ana", "created as STUDENT", AT);
    }

    @Test
    void aValidRecordKeepsEveryField() {
        AdminChange change = valid();

        assertThat(change.getActorId()).isEqualTo(1L);
        assertThat(change.getActorUsername()).isEqualTo("admin");
        assertThat(change.getKind()).isEqualTo(AdminChangeKind.USER_CREATED);
        assertThat(change.getTargetType()).isEqualTo("USER");
        assertThat(change.getTargetId()).isEqualTo(5L);
        assertThat(change.getTargetLabel()).isEqualTo("ana");
        assertThat(change.getSummary()).isEqualTo("created as STUDENT");
        assertThat(change.getOccurredAt()).isEqualTo(AT);
    }

    @Test
    void targetIdAndLabelAreOptional() {
        AdminChange change = AdminChange.of(1L, "admin", AdminChangeKind.STUDENT_IMPORT, "IMPORT", null, " ", "3 created", AT);

        assertThat(change.getTargetId()).isNull();
        assertThat(change.getTargetLabel()).isNull();
    }

    @Test
    void aMissingActorIsRefused() {
        assertThatThrownBy(() -> AdminChange.of(null, "admin", AdminChangeKind.USER_CREATED, "USER", 1L, null, "x", AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("actor");
        assertThatThrownBy(() -> AdminChange.of(1L, " ", AdminChangeKind.USER_CREATED, "USER", 1L, null, "x", AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("actor");
    }

    @Test
    void aMissingKindIsRefused() {
        assertThatThrownBy(() -> AdminChange.of(1L, "admin", null, "USER", 1L, null, "x", AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("kind");
    }

    @Test
    void aMissingTargetTypeIsRefused() {
        assertThatThrownBy(() -> AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, null, 1L, null, "x", AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("target");
        assertThatThrownBy(() -> AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "", 1L, null, "x", AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("target");
    }

    @Test
    void aMissingSummaryOrTimeIsRefused() {
        assertThatThrownBy(() -> AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "USER", 1L, null, null, AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("summary");
        assertThatThrownBy(() -> AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "USER", 1L, null, "x", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("time");
    }

    @Test
    void anOverLongSummaryOrLabelIsRefused() {
        String longSummary = "x".repeat(AdminChange.SUMMARY_MAX + 1);
        String longLabel = "x".repeat(AdminChange.TARGET_LABEL_MAX + 1);

        assertThatThrownBy(() -> AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "USER", 1L, null, longSummary, AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("summary");
        assertThatThrownBy(() -> AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "USER", 1L, longLabel, "x", AT))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("label");
        assertThat(AdminChange.of(1L, "admin", AdminChangeKind.USER_CREATED, "USER", 1L, null,
                "x".repeat(AdminChange.SUMMARY_MAX), AT).getSummary()).hasSize(AdminChange.SUMMARY_MAX);
    }
}
