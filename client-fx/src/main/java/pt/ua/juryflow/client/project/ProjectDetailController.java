package pt.ua.juryflow.client.project;

import java.util.List;
import java.util.Set;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.text.StatusTexts;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.FileSaver;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.deliverable.model.DeliverableRowResponse;
import pt.ua.juryflow.client.deliverable.model.SubmissionResponse;
import pt.ua.juryflow.client.deliverable.model.SubmissionStatus;
import pt.ua.juryflow.client.project.model.MyGradeResponse;
import pt.ua.juryflow.client.project.model.ProjectEventResponse;
import pt.ua.juryflow.client.workflow.Ui;

/**
 * One project: workflow stepper, next step, group, deliverables, history, own grade (student), supervisor change (admin).
 * Param: a project id, or null for a student's own project.
 */
public class ProjectDetailController extends BaseController {

    private static final Set<WorkflowState> SUPERVISOR_CHANGE = Set.of(
            WorkflowState.SUPERVISOR_ASSIGNED, WorkflowState.IN_PROGRESS, WorkflowState.FINAL_SUBMITTED);

    private record Loaded(ProjectResponse project, List<ProjectEventResponse> events, List<DeliverableRowResponse> rows,
                          MyGradeResponse grade, boolean gradeMissing, List<UserResponse> professors) {
    }

    @FXML
    private Label zoneHint;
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
    private FlowPane stepper;
    @FXML
    private VBox reviewAlert;
    @FXML
    private Label reviewText;
    @FXML
    private Label nextText;
    @FXML
    private HBox nextActions;
    @FXML
    private Label summary;
    @FXML
    private VBox members;
    @FXML
    private Label supervisor;
    @FXML
    private VBox gradeCard;
    @FXML
    private Label gradeValue;
    @FXML
    private Label gradeNote;
    @FXML
    private VBox reassignCard;
    @FXML
    private ComboBox<UserResponse> supervisorChoice;
    @FXML
    private Button reassignButton;
    @FXML
    private VBox deliverables;
    @FXML
    private VBox history;
    @FXML
    private Label historyTitle;

    private Object lastParam;
    private ProjectResponse project;

    @FXML
    private void initialize() {
        supervisorChoice.setConverter(new StringConverter<>() {
            @Override
            public String toString(UserResponse user) {
                return user == null ? "" : user.fullName();
            }

            @Override
            public UserResponse fromString(String text) {
                return null;
            }
        });
    }

    @Override
    public void onShow(Object param) {
        zoneHint.setText(Ui.zoneHint().getText());
        lastParam = param;
        clearMessages();
        boolean staff = !app.session().isStudent();
        boolean admin = app.session().isAdmin();
        Long id = param instanceof Long value ? value : null;
        run(() -> {
            var projects = app.services().projects();
            ProjectResponse found = id != null ? projects.get(id) : projects.currentProject();
            if (found == null) {
                return null;
            }
            List<ProjectEventResponse> events = projects.events(found.id());
            List<DeliverableRowResponse> rows = app.services().deliverables().list(found.id());
            MyGradeResponse grade = null;
            if (!staff && found.state() == WorkflowState.CLOSED) {
                try {
                    grade = projects.myGrade(found.id());
                } catch (ApiException e) {
                    grade = null;
                }
            }
            List<UserResponse> professors = admin && SUPERVISOR_CHANGE.contains(found.state())
                    ? app.services().professors().listActive() : List.of();
            return new Loaded(found, events, rows, grade, !staff && found.state() != WorkflowState.CLOSED, professors);
        }, this::render);
    }

    private void render(Loaded loaded) {
        Ui.show(empty, loaded == null);
        Ui.show(body, loaded != null);
        if (loaded == null) {
            title.setText("My project");
            empty.getChildren().setAll(Ui.emptyState("You have no project yet",
                    "Send a proposal to start. The professors evaluate it and you are notified of the decision.",
                    Ui.button("Propose a project", "button-primary", () -> app.navigator().go(Screen.PROPOSAL_FORM, null))));
            return;
        }
        project = loaded.project();
        boolean student = app.session().isStudent();
        title.setText(project.theme());
        StatusBadge.apply(stateBadge, project.state());
        subtitle.setText("Last update " + Formats.dateTime(project.updatedAt()));
        renderStepper(project.state());
        String comment = project.reviewComment();
        boolean showComment = comment != null && !comment.isBlank()
                && (project.state() == WorkflowState.CHANGES_REQUESTED || project.state() == WorkflowState.REJECTED);
        Ui.show(reviewAlert, showComment);
        reviewText.setText(showComment ? comment : "");
        nextText.setText(StatusTexts.of(project.state()).description());
        renderNextActions(student);
        summary.setText(project.summary());
        members.getChildren().setAll(project.members().stream()
                .map(m -> Ui.label(m.fullName(), "field-label")).toList());
        supervisor.setText(project.supervisor() == null ? "Not assigned yet" : project.supervisor().fullName());
        renderGrade(student, loaded);
        renderReassign(loaded.professors());
        renderDeliverables(loaded.rows(), student);
        renderHistory(loaded.events());
    }

    private void renderStepper(WorkflowState current) {
        stepper.getChildren().clear();
        for (WorkflowState state : WorkflowState.values()) {
            Label step = new Label(StatusTexts.of(state).label());
            step.getStyleClass().add("step");
            int diff = state.compareTo(current);
            if (diff == 0) {
                step.getStyleClass().add(current == WorkflowState.REJECTED ? "step-stopped" : "step-current");
            } else if (diff < 0 && state != WorkflowState.CHANGES_REQUESTED && state != WorkflowState.REJECTED) {
                step.getStyleClass().add("step-done");
            } else {
                step.getStyleClass().add("step-todo");
            }
            stepper.getChildren().add(step);
        }
    }

    private void renderNextActions(boolean student) {
        nextActions.getChildren().clear();
        WorkflowState state = project.state();
        if (student && state == WorkflowState.CHANGES_REQUESTED) {
            nextActions.getChildren().add(Ui.button("Edit and resubmit", "button-primary",
                    () -> app.navigator().go(Screen.PROPOSAL_FORM, project.id())));
        }
        if (student && (state == WorkflowState.SUPERVISOR_ASSIGNED || state == WorkflowState.IN_PROGRESS)) {
            nextActions.getChildren().add(Ui.button("Submit a deliverable", "button-primary",
                    () -> app.navigator().go(Screen.DELIVERABLE_SUBMISSION, null)));
        }
        if (!student && (state == WorkflowState.PROPOSED || state == WorkflowState.UNDER_EVALUATION)) {
            nextActions.getChildren().add(Ui.button("Review the proposal", "button-primary",
                    () -> app.navigator().go(Screen.PROPOSAL_REVIEW, project.id())));
        }
        Ui.show(nextActions, !nextActions.getChildren().isEmpty());
    }

    private void renderGrade(boolean student, Loaded loaded) {
        Ui.show(gradeCard, student);
        if (!student) {
            return;
        }
        if (loaded.grade() != null) {
            gradeValue.setText(Formats.grade(loaded.grade().finalGrade()) + " / " + loaded.grade().scale());
            gradeNote.setText("Published on " + Formats.date(loaded.grade().closedAt()) + ".");
        } else {
            gradeValue.setText(Formats.EMPTY);
            gradeNote.setText(loaded.gradeMissing()
                    ? "Your final grade is published when the project is closed, after the defence and the jury grading."
                    : "No grade is available for you on this project.");
        }
    }

    private void renderReassign(List<UserResponse> professors) {
        boolean allowed = app.session().isAdmin() && SUPERVISOR_CHANGE.contains(project.state());
        Ui.show(reassignCard, allowed);
        if (allowed) {
            Long current = project.supervisor() == null ? null : project.supervisor().id();
            supervisorChoice.setItems(FXCollections.observableArrayList(
                    professors.stream().filter(p -> !p.id().equals(current)).toList()));
        }
    }

    @FXML
    private void onReassign() {
        UserResponse target = supervisorChoice.getValue();
        if (target == null || isBusy()) {
            showError("Choose the new supervisor first.");
            return;
        }
        if (!Dialogs.confirm(window(), "Change the supervisor",
                "Hand \"" + project.theme() + "\" to " + target.fullName() + "? The history keeps a note of the change.", "Reassign")) {
            return;
        }
        run(() -> app.services().projects().reassignSupervisor(project.id(), target.id()), updated -> {
            onShow(lastParam);
            showSuccess("Supervisor changed to " + target.fullName() + ".");
        });
    }

    private void renderDeliverables(List<DeliverableRowResponse> rows, boolean student) {
        deliverables.getChildren().clear();
        if (rows.isEmpty()) {
            deliverables.getChildren().add(Ui.emptyState("No milestones yet",
                    "The administrator has not defined the milestones of this edition."));
            return;
        }
        TableView<DeliverableRowResponse> table = new TableView<>(FXCollections.observableArrayList(rows));
        table.setId("deliverableTable");
        table.getColumns().add(Ui.textColumn("Milestone", 200, r -> r.milestone().name()));
        table.getColumns().add(Ui.textColumn("Deadline", 150, r -> Formats.dateTime(r.milestone().deadline())));
        table.getColumns().add(Ui.<DeliverableRowResponse>nodeColumn("Status", 200, this::statusCell));
        table.getColumns().add(Ui.textColumn("File", 220, r -> r.submission() == null ? Formats.EMPTY
                : r.submission().fileName() + " (" + Formats.fileSize(r.submission().sizeBytes()) + ")"));
        table.getColumns().add(Ui.<DeliverableRowResponse>nodeColumn("", 230, r -> actionsCell(r, student)));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Ui.fit(table);
        deliverables.getChildren().add(table);
    }

    private javafx.scene.Node statusCell(DeliverableRowResponse row) {
        SubmissionResponse s = row.submission();
        if (s == null) {
            return StatusBadge.text("Not submitted", "neutral");
        }
        HBox box = new HBox(6, StatusBadge.text("v" + s.version(), "accent"),
                s.status() == SubmissionStatus.ACKNOWLEDGED ? StatusBadge.text("Acknowledged", "success")
                        : StatusBadge.text("Submitted", "neutral"));
        if (s.late()) {
            box.getChildren().add(StatusBadge.text("Late", "warning"));
        }
        return box;
    }

    private javafx.scene.Node actionsCell(DeliverableRowResponse row, boolean student) {
        HBox box = new HBox(6);
        SubmissionResponse s = row.submission();
        if (s != null) {
            box.getChildren().add(Ui.button("Download", "button-ghost", () -> download(s)));
            if (!student && s.status() == SubmissionStatus.SUBMITTED) {
                box.getChildren().add(Ui.button("Review", "button-ghost",
                        () -> app.navigator().go(Screen.DELIVERABLE_REVIEW, s.id())));
            }
        }
        if (student && (project.state() == WorkflowState.SUPERVISOR_ASSIGNED || project.state() == WorkflowState.IN_PROGRESS)
                && (s == null || s.status() == SubmissionStatus.SUBMITTED)) {
            box.getChildren().add(Ui.button(s == null ? "Submit" : "Replace", "button-ghost",
                    () -> app.navigator().go(Screen.DELIVERABLE_SUBMISSION, row.milestone().id())));
        }
        return box;
    }

    private void download(SubmissionResponse submission) {
        run(() -> app.services().deliverables().download(submission.id()), file -> {
            if (FileSaver.save(window(), file).isPresent()) {
                showSuccess("Saved " + file.fileName() + ".");
            }
        });
    }

    private void renderHistory(List<ProjectEventResponse> events) {
        history.getChildren().clear();
        historyTitle.setText("History (" + events.size() + ")");
        if (events.isEmpty()) {
            history.getChildren().add(Ui.label("Nothing has happened yet.", "muted"));
            return;
        }
        for (ProjectEventResponse event : events) {
            String what = event.toState() == null ? readable(event.action())
                    : StatusTexts.of(event.toState()).label();
            VBox item = new VBox(Ui.label(what, "field-label"),
                    Ui.label(Formats.dateTime(event.at()) + " by "
                            + (event.actor() == null ? "the system" : event.actor().fullName()), "muted"));
            if (event.comment() != null && !event.comment().isBlank()) {
                item.getChildren().add(Ui.label(event.comment()));
            }
            item.getStyleClass().add("history-item");
            history.getChildren().add(item);
        }
    }

    private static String readable(String action) {
        String text = action == null ? "" : action.replace('_', ' ').toLowerCase();
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
