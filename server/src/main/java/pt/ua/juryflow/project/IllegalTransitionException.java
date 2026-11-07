package pt.ua.juryflow.project;

import pt.ua.juryflow.common.error.ConflictException;

/** HTTP 409 with code ILLEGAL_TRANSITION: the state machine does not allow this move. */
public class IllegalTransitionException extends ConflictException {

    public static final String CODE = "ILLEGAL_TRANSITION";

    public IllegalTransitionException(WorkflowState from, WorkflowState to) {
        super(CODE, "A project in state " + from + " cannot move to " + to);
    }
}
