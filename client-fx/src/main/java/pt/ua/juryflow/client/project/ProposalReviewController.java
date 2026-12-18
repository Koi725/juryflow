package pt.ua.juryflow.client.project;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.text.StatusTexts;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.project.model.DecisionKind;
import pt.ua.juryflow.client.project.model.DecisionRequest;
import pt.ua.juryflow.client.project.model.ProposalValidation;
import pt.ua.juryflow.client.workflow.Ui;

/** A professor evaluates a proposal: start the evaluation, then approve (with a supervisor), reject or ask for changes. Param: project id. */
public class ProposalReviewController extends BaseController {

    private record Loaded(ProjectResponse project, List<UserResponse> professors) {
    }

    @FXML
    private Label title;
    @FXML
    private Label stateBadge;
    @FXML
    private Label subtitle;
    @FXML
    private VBox empty;
    @FXML
    private VBox body;
    @FXML
    private Label summary;
    @FXML
    private Label members;
    @FXML
    private VBox startCard;
    @FXML
    private VBox decisionCard;
    @FXML
    private ToggleGroup decisionGroup;
    @FXML
    private RadioButton approve;
    @FXML
    private RadioButton requestChanges;
    @FXML
    private RadioButton reject;
    @FXML
    private VBox supervisorField;
    @FXML
    private ComboBox<UserResponse> supervisor;
    @FXML
    private Label supervisorError;
    @FXML
    private VBox commentField;
    @FXML
    private Label commentLabel;
    @FXML
    private TextArea comment;
    @FXML
    private Label commentError;
    @FXML
    private Button decideButton;
    @FXML
    private VBox doneCard;
    @FXML
    private Label doneText;

    private ProjectResponse project;
    private Object lastParam;

    @FXML
    private void initialize() {
        supervisor.setConverter(new StringConverter<>() {
            @Override
            public String toString(UserResponse user) {
                return user == null ? "" : user.fullName();
            }

            @Override
            public UserResponse fromString(String text) {
                return null;
            }
        });
        decisionGroup.selectedToggleProperty().addListener((o, a, b) -> updateDecisionForm());
    }

    @Override
    public void onShow(Object param) {
        lastParam = param;
        clearMessages();
        if (!(param instanceof Long id)) {
            Ui.show(body, false);
            Ui.show(empty, true);
            empty.getChildren().setAll(Ui.emptyState("No proposal selected",
                    "Open a proposal from your dashboard to review it.",
                    Ui.button("Go to the dashboard", "button-primary", () -> app.navigator().goHome())));
            return;
        }
        run(() -> {
            ProjectResponse found = app.services().projects().get(id);
            List<UserResponse> professors = found.state() == WorkflowState.UNDER_EVALUATION
                    ? app.services().professors().listActive() : List.of();
            return new Loaded(found, professors);
        }, this::render);
    }

    private void render(Loaded loaded) {
        Ui.show(empty, false);
        Ui.show(body, true);
        project = loaded.project();
        title.setText(project.theme());
        StatusBadge.apply(stateBadge, project.state());
        subtitle.setText(StatusTexts.of(project.state()).description());
        summary.setText(project.summary());
        members.setText(project.members().stream().map(PersonRef::fullName).collect(Collectors.joining(", ")));
        WorkflowState state = project.state();
        Ui.show(startCard, state == WorkflowState.PROPOSED);
        Ui.show(decisionCard, state == WorkflowState.UNDER_EVALUATION);
        Ui.show(doneCard, state != WorkflowState.PROPOSED && state != WorkflowState.UNDER_EVALUATION);
        if (doneCard.isManaged()) {
            doneText.setText("This proposal is \"" + StatusTexts.of(state).label() + "\"."
                    + (project.reviewComment() == null ? "" : " Comment: " + project.reviewComment()));
        }
        supervisor.setItems(FXCollections.observableArrayList(loaded.professors()));
        comment.clear();
        approve.setSelected(true);
        updateDecisionForm();
    }

    private DecisionKind kind() {
        if (reject.isSelected()) {
            return DecisionKind.REJECT;
        }
        return requestChanges.isSelected() ? DecisionKind.REQUEST_CHANGES : DecisionKind.APPROVE;
    }

    private void updateDecisionForm() {
        DecisionKind kind = kind();
        Ui.show(supervisorField, kind == DecisionKind.APPROVE);
        Ui.show(commentField, kind != DecisionKind.APPROVE);
        Ui.text(supervisorError, null);
        Ui.text(commentError, null);
        commentLabel.setText(kind == DecisionKind.REJECT ? "Why is it rejected?" : "What should the group change?");
        decideButton.setText(switch (kind) {
            case APPROVE -> "Approve proposal";
            case REJECT -> "Reject proposal";
            case REQUEST_CHANGES -> "Send back for changes";
        });
        decideButton.getStyleClass().removeAll("button-primary", "button-danger");
        decideButton.getStyleClass().add(kind == DecisionKind.REJECT ? "button-danger" : "button-primary");
    }

    @FXML
    private void onStart() {
        if (isBusy()) {
            return;
        }
        run(() -> app.services().projects().startEvaluation(project.id()), p -> {
            onShow(lastParam);
            showSuccess("The evaluation has started.");
        });
    }

    @FXML
    private void onDecide() {
        if (isBusy()) {
            return;
        }
        clearMessages();
        DecisionKind kind = kind();
        UserResponse chosen = supervisor.getValue();
        Long supervisorId = chosen == null ? null : chosen.id();
        String text = comment.getText() == null ? "" : comment.getText().trim();
        Map<String, String> errors = ProposalValidation.validateDecision(kind, text, supervisorId);
        Ui.text(supervisorError, errors.get("supervisorId"));
        Ui.text(commentError, errors.get("comment"));
        if (!errors.isEmpty()) {
            return;
        }
        if (kind != DecisionKind.APPROVE && !Dialogs.confirm(window(), "Confirm the decision",
                kind == DecisionKind.REJECT ? "The project stops and the students are free to propose another one."
                        : "The group will edit the proposal and submit it again.", decideButton.getText())) {
            return;
        }
        DecisionRequest request = new DecisionRequest(kind, kind == DecisionKind.APPROVE ? null : text,
                kind == DecisionKind.APPROVE ? supervisorId : null);
        run(() -> app.services().projects().decide(project.id(), request), p -> {
            onShow(lastParam);
            showSuccess("Decision saved: " + StatusTexts.of(p.state()).label() + ".");
        });
    }

    @FXML
    private void onOpenProject() {
        app.navigator().go(Screen.PROJECT_STAFF, project.id());
    }
}
