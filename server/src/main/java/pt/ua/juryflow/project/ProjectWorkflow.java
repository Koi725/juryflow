package pt.ua.juryflow.project;

import static pt.ua.juryflow.project.WorkflowState.*;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** The explicit state machine: every allowed transition is listed here, anything else is refused. */
public final class ProjectWorkflow {

    private static final Map<WorkflowState, Set<WorkflowState>> ALLOWED = new EnumMap<>(WorkflowState.class);

    static {
        ALLOWED.put(PROPOSED, Set.of(UNDER_EVALUATION));
        ALLOWED.put(UNDER_EVALUATION, Set.of(APPROVED, REJECTED, CHANGES_REQUESTED));
        ALLOWED.put(CHANGES_REQUESTED, Set.of(PROPOSED));
        ALLOWED.put(REJECTED, Set.of());
        ALLOWED.put(APPROVED, Set.of(SUPERVISOR_ASSIGNED));
        ALLOWED.put(SUPERVISOR_ASSIGNED, Set.of(IN_PROGRESS));
        ALLOWED.put(IN_PROGRESS, Set.of(FINAL_SUBMITTED));
        ALLOWED.put(FINAL_SUBMITTED, Set.of(DEFENCE_SCHEDULED));
        ALLOWED.put(DEFENCE_SCHEDULED, Set.of(DEFENDED));
        ALLOWED.put(DEFENDED, Set.of(GRADED));
        ALLOWED.put(GRADED, Set.of(CLOSED));
        ALLOWED.put(CLOSED, Set.of());
    }

    private ProjectWorkflow() {
    }

    public static Set<WorkflowState> nextStates(WorkflowState from) {
        return ALLOWED.get(from);
    }

    public static boolean canTransition(WorkflowState from, WorkflowState to) {
        return ALLOWED.get(from).contains(to);
    }

    public static boolean isTerminal(WorkflowState state) {
        return ALLOWED.get(state).isEmpty();
    }

    /** @throws IllegalTransitionException (HTTP 409) when the move is not in the table */
    public static void requireTransition(WorkflowState from, WorkflowState to) {
        if (!canTransition(from, to)) {
            throw new IllegalTransitionException(from, to);
        }
    }
}
