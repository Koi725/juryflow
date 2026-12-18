package pt.ua.juryflow.client.dashboard;

import java.util.List;
import java.util.stream.Collectors;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.text.StatusTexts;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.project.model.ProjectService;
import pt.ua.juryflow.client.workflow.Ui;

/** The student's home: the current project, what happens next, and the shortcuts that make sense for its state. */
public class StudentDashboardController extends BaseController {

    @FXML
    private Label title;
    @FXML
    private VBox content;

    @Override
    public void onShow(Object param) {
        title.setText("Welcome, " + firstName(app.session().user().fullName()));
        clearMessages();
        run(() -> app.services().projects().mine(), this::render);
    }

    private void render(List<ProjectResponse> mine) {
        content.getChildren().clear();
        ProjectResponse current = ProjectService.current(mine);
        if (current == null) {
            renderWithoutProject(mine);
            return;
        }
        Label theme = Ui.label(current.theme(), "section-title");
        HBox head = new HBox(12, theme, StatusBadge.of(current.state()));
        head.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        VBox next = Ui.card("What happens next",
                Ui.label(StatusTexts.of(current.state()).description(), "muted"));
        next.getStyleClass().add("card-accent");

        if (current.state() == WorkflowState.CHANGES_REQUESTED && current.reviewComment() != null) {
            VBox alert = new VBox(Ui.label("Comment from the evaluator", "alert-title"), Ui.label(current.reviewComment()));
            alert.getStyleClass().addAll("alert", "alert-warning");
            content.getChildren().add(alert);
        }

        HBox stats = new HBox(14,
                Ui.stat(String.valueOf(current.members().size()), "Group members"),
                Ui.stat(current.supervisor() == null ? Formats.EMPTY : current.supervisor().fullName(), "Supervisor"),
                Ui.stat(Formats.date(current.updatedAt()), "Last update"));

        HBox actions = new HBox(Ui.button("Open project", "button-primary",
                () -> app.navigator().go(Screen.PROJECT_DETAIL, null)));
        actions.getStyleClass().add("actions");
        if (current.state() == WorkflowState.CHANGES_REQUESTED) {
            actions.getChildren().add(Ui.button("Edit and resubmit", "button-ghost",
                    () -> app.navigator().go(Screen.PROPOSAL_FORM, current.id())));
        }
        if (current.state() == WorkflowState.SUPERVISOR_ASSIGNED || current.state() == WorkflowState.IN_PROGRESS) {
            actions.getChildren().add(Ui.button("Submit a deliverable", "button-ghost",
                    () -> app.navigator().go(Screen.DELIVERABLE_SUBMISSION, null)));
        }
        VBox project = Ui.card(null, head,
                Ui.label("Group: " + names(current.members()), "muted"), actions);
        content.getChildren().addAll(project, stats, next);
    }

    private void renderWithoutProject(List<ProjectResponse> mine) {
        boolean rejected = mine.stream().anyMatch(p -> p.state() == WorkflowState.REJECTED);
        if (rejected) {
            ProjectResponse last = mine.get(0);
            VBox alert = new VBox(Ui.label("Your last proposal was rejected", "alert-title"),
                    Ui.label(last.reviewComment() == null ? StatusTexts.of(WorkflowState.REJECTED).description()
                            : last.reviewComment()));
            alert.getStyleClass().addAll("alert", "alert-error");
            content.getChildren().add(alert);
        }
        content.getChildren().add(Ui.emptyState("You have no project yet",
                "Form a group of 2 to 5 students and send a proposal. The professors evaluate it and you are notified.",
                Ui.button("Propose a project", "button-primary", () -> app.navigator().go(Screen.PROPOSAL_FORM, null))));
    }

    private static String names(List<PersonRef> members) {
        return members.stream().map(PersonRef::fullName).collect(Collectors.joining(", "));
    }

    private static String firstName(String fullName) {
        return fullName == null || fullName.isBlank() ? "" : fullName.trim().split("\\s+")[0];
    }
}
