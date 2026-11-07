package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import pt.ua.juryflow.common.error.ConflictException;

class ProjectWorkflowTest {

    /** The table from docs/domain.md, written out independently of the implementation. */
    private static final Map<WorkflowState, Set<WorkflowState>> EXPECTED = Map.ofEntries(
            Map.entry(WorkflowState.PROPOSED, Set.of(WorkflowState.UNDER_EVALUATION)),
            Map.entry(WorkflowState.UNDER_EVALUATION,
                    Set.of(WorkflowState.APPROVED, WorkflowState.REJECTED, WorkflowState.CHANGES_REQUESTED)),
            Map.entry(WorkflowState.CHANGES_REQUESTED, Set.of(WorkflowState.PROPOSED)),
            Map.entry(WorkflowState.REJECTED, Set.of()),
            Map.entry(WorkflowState.APPROVED, Set.of(WorkflowState.SUPERVISOR_ASSIGNED)),
            Map.entry(WorkflowState.SUPERVISOR_ASSIGNED, Set.of(WorkflowState.IN_PROGRESS)),
            Map.entry(WorkflowState.IN_PROGRESS, Set.of(WorkflowState.FINAL_SUBMITTED)),
            Map.entry(WorkflowState.FINAL_SUBMITTED, Set.of(WorkflowState.DEFENCE_SCHEDULED)),
            Map.entry(WorkflowState.DEFENCE_SCHEDULED, Set.of(WorkflowState.DEFENDED)),
            Map.entry(WorkflowState.DEFENDED, Set.of(WorkflowState.GRADED)),
            Map.entry(WorkflowState.GRADED, Set.of(WorkflowState.CLOSED)),
            Map.entry(WorkflowState.CLOSED, Set.of()));

    static Stream<Arguments> allowed() {
        return EXPECTED.entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(to -> Arguments.of(entry.getKey(), to)));
    }

    static Stream<Arguments> illegal() {
        return Stream.of(WorkflowState.values()).flatMap(from -> Stream.of(WorkflowState.values())
                .filter(to -> !EXPECTED.get(from).contains(to))
                .map(to -> Arguments.of(from, to)));
    }

    @Test
    void theTableCoversEveryStateAndHasTheExpectedNumberOfMoves() {
        assertThat(EXPECTED.keySet()).containsExactlyInAnyOrder(WorkflowState.values());
        assertThat(allowed().count()).isEqualTo(12);
        assertThat(illegal().count()).isEqualTo(12 * 12 - 12);
    }

    @ParameterizedTest(name = "{0} -> {1} is allowed")
    @MethodSource("allowed")
    void everyAllowedTransitionPasses(WorkflowState from, WorkflowState to) {
        assertThat(ProjectWorkflow.canTransition(from, to)).isTrue();
        assertThatCode(() -> ProjectWorkflow.requireTransition(from, to)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} -> {1} is refused")
    @MethodSource("illegal")
    void everyOtherTransitionIsRefusedWithAConflictAndACode(WorkflowState from, WorkflowState to) {
        assertThat(ProjectWorkflow.canTransition(from, to)).isFalse();
        assertThatThrownBy(() -> ProjectWorkflow.requireTransition(from, to))
                .isInstanceOf(IllegalTransitionException.class)
                .isInstanceOf(ConflictException.class)
                .satisfies(error -> {
                    IllegalTransitionException conflict = (IllegalTransitionException) error;
                    assertThat(conflict.getStatus().value()).isEqualTo(409);
                    assertThat(conflict.getCode()).isEqualTo("ILLEGAL_TRANSITION");
                    assertThat(conflict.getMessage()).contains(from.name()).contains(to.name());
                });
    }

    @Test
    void onlyRejectedAndClosedAreTerminal() {
        List<WorkflowState> terminal = Stream.of(WorkflowState.values()).filter(ProjectWorkflow::isTerminal).toList();

        assertThat(terminal).containsExactlyInAnyOrder(WorkflowState.REJECTED, WorkflowState.CLOSED);
    }

    @ParameterizedTest
    @EnumSource(WorkflowState.class)
    void nextStatesMatchTheTable(WorkflowState state) {
        assertThat(ProjectWorkflow.nextStates(state)).containsExactlyInAnyOrderElementsOf(EXPECTED.get(state));
    }

    @Test
    void onlyARejectedProjectFreesItsStudents() {
        for (WorkflowState state : WorkflowState.values()) {
            assertThat(state.occupiesStudents()).isEqualTo(state != WorkflowState.REJECTED);
        }
    }

    @Test
    void deliverablesAreAcceptedOnlyWhileTheProjectIsOpenForWork() {
        List<WorkflowState> open = Stream.of(WorkflowState.values()).filter(WorkflowState::acceptsDeliverables).toList();

        assertThat(open).containsExactlyInAnyOrder(WorkflowState.SUPERVISOR_ASSIGNED, WorkflowState.IN_PROGRESS);
    }

    @Test
    void theDefenceHasTakenPlaceFromDefendedOn() {
        List<WorkflowState> held = Stream.of(WorkflowState.values()).filter(WorkflowState::hasDefenceTakenPlace).toList();

        assertThat(held).containsExactlyInAnyOrder(WorkflowState.DEFENDED, WorkflowState.GRADED, WorkflowState.CLOSED);
    }
}
