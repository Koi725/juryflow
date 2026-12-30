package pt.ua.juryflow.client.dashboard;

import java.util.ArrayList;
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
        title.setText("Welcome, " + NeedsNow.firstName(app.session().user().fullName()));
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

        HBox stats = new HBox(14,
                Ui.stat(String.valueOf(current.members().size()), "Group members"),
                Ui.stat(current.supervisor() == null ? Formats.EMPTY : current.supervisor().fullName(), "Supervisor"),
                Ui.stat(Formats.date(current.updatedAt()), "Last update"));

        HBox actions = new HBox(Ui.button("Open project", "button-ghost",
                () -> app.navigator().go(Screen.PROJECT_DETAIL, null)));
        actions.getStyleClass().add("actions");
        VBox project = Ui.card(null, head,
                Ui.label("Group: " + names(current.members()), "muted"), actions);
        content.getChildren().addAll(needsNow(items(current)), project, stats, next);
    }

    /** What the student can do now for the project, most urgent first. */
    private static List<NeedsNow.Item> items(ProjectResponse current) {
        List<NeedsNow.Item> items = new ArrayList<>();
        if (current.state() == WorkflowState.CHANGES_REQUESTED) {
            items.add(new NeedsNow.Item("Change your proposal",
                    current.reviewComment() == null ? "The evaluator asked for changes." : current.reviewComment(),
                    "Edit and resubmit", Screen.PROPOSAL_FORM, current.id()));
        }
        if (current.state() == WorkflowState.SUPERVISOR_ASSIGNED || current.state() == WorkflowState.IN_PROGRESS) {
            items.add(new NeedsNow.Item("Submit a deliverable", current.theme(),
                    "Submit a deliverable", Screen.DELIVERABLE_SUBMISSION, null));
        }
        return items;
    }

    private void renderWithoutProject(List<ProjectResponse> mine) {
        boolean rejected = mine.stream().anyMatch(p -> p.state() == WorkflowState.REJECTED);
        String detail = "Form a group of 2 to 5 students and send a proposal.";
        content.getChildren().add(needsNow(List.of(new NeedsNow.Item("You have no project yet", detail,
                "Propose a project", Screen.PROPOSAL_FORM, null))));
        if (rejected) {
            ProjectResponse last = mine.get(0);
            VBox alert = new VBox(Ui.label("Your last proposal was rejected", "alert-title"),
                    Ui.label(last.reviewComment() == null ? StatusTexts.of(WorkflowState.REJECTED).description()
                            : last.reviewComment()));
            alert.getStyleClass().addAll("alert", "alert-error");
            content.getChildren().add(alert);
        }
    }

    private VBox needsNow(List<NeedsNow.Item> items) {
        VBox whenEmpty = Ui.emptyState(NeedsNow.NOTHING,
                "Your supervisor or the evaluators act next and you are notified. Open your project to follow its progress.",
                Ui.button("Open project", "button-primary", () -> app.navigator().go(Screen.PROJECT_DETAIL, null)));
        return NeedsNow.card(items, item -> app.navigator().go(item.screen(), item.param()), whenEmpty);
    }

    private static String names(List<PersonRef> members) {
        return members.stream().map(PersonRef::fullName).collect(Collectors.joining(", "));
    }
}
