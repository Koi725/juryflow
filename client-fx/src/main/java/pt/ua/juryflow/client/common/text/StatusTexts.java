package pt.ua.juryflow.client.common.text;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.Map;
import pt.ua.juryflow.client.common.model.WorkflowState;

/** Label, colour tone and explanation of every workflow state. */
public final class StatusTexts {

    /** {@code tone} is one of neutral, accent, success, warning, danger. */
    public record StatusInfo(String label, String tone, String description) {
    }

    private static final Map<WorkflowState, StatusInfo> BY_STATE = TextResources.read("status.json", new TypeReference<>() { });

    private StatusTexts() {
    }

    public static StatusInfo of(WorkflowState state) {
        return BY_STATE.getOrDefault(state, new StatusInfo(state.name(), "neutral", ""));
    }
}
