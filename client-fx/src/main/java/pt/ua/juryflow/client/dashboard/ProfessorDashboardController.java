package pt.ua.juryflow.client.dashboard;

import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.defence.model.DefenceWithProjectResponse;
import pt.ua.juryflow.client.project.model.SupervisedProjectResponse;
import pt.ua.juryflow.client.workflow.Ui;

/** The professor's home: proposals to evaluate, supervised projects with pending actions, own juries, and (admins) projects in progress. */
public class ProfessorDashboardController extends BaseController {

    private static final WorkflowState[] IN_PROGRESS = {WorkflowState.SUPERVISOR_ASSIGNED, WorkflowState.IN_PROGRESS,
            WorkflowState.FINAL_SUBMITTED, WorkflowState.DEFENCE_SCHEDULED, WorkflowState.DEFENDED, WorkflowState.GRADED};

    private record Loaded(List<ProjectResponse> pending, List<SupervisedProjectResponse> supervised,
                          List<DefenceWithProjectResponse> juries, List<ProjectResponse> inProgress) {
    }

    @FXML
    private Label zoneHint;
    @FXML
    private Label title;
    @FXML
    private VBox needsNow;
    @FXML
    private HBox stats;
    @FXML
    private VBox pending;
    @FXML
    private VBox supervised;
    @FXML
    private VBox juries;
    @FXML
    private VBox inProgressCard;
    @FXML
    private VBox inProgress;

    @Override
    public void onShow(Object param) {
        zoneHint.setText(Ui.zoneHint().getText());
        title.setText("Welcome, " + NeedsNow.firstName(app.session().user().fullName()));
        clearMessages();
        boolean admin = app.session().isAdmin();
        run(() -> new Loaded(
                app.services().projects().list(),
                app.services().projects().supervised(),
                juries(),
                admin ? app.services().projects().list(IN_PROGRESS) : List.of()), this::render);
    }

    /** The jury list is a secondary section: if it fails the rest of the dashboard still shows. */
    private List<DefenceWithProjectResponse> juries() {
        try {
            return app.services().defences().jury();
        } catch (pt.ua.juryflow.client.common.api.ApiException e) {
            return List.of();
        }
    }

    private void renderNeedsNow(Loaded loaded) {
        List<NeedsNow.Item> items = new ArrayList<>();
        for (ProjectResponse proposal : loaded.pending()) {
            items.add(new NeedsNow.Item("Evaluate a proposal", proposal.theme(), "Review",
                    Screen.PROPOSAL_REVIEW, proposal.id()));
        }
        for (SupervisedProjectResponse s : loaded.supervised()) {
            if (s.awaitingReview() > 0) {
                items.add(new NeedsNow.Item(NeedsNow.plural(s.awaitingReview(), "file", "files") + " to review",
                        s.project().theme(), "Review files", Screen.DELIVERABLE_REVIEW, null));
            }
            if (s.needsDefence()) {
                items.add(new NeedsNow.Item("Schedule the defence", s.project().theme(), "Schedule",
                        Screen.DEFENCE_SCHEDULING, s.project().id()));
            }
        }
        VBox whenEmpty = Ui.emptyState(NeedsNow.NOTHING,
                "New proposals and files to review appear here. Meanwhile, open the deliverable reviews or compare editions.",
                Ui.button("Open deliverable reviews", "button-primary",
                        () -> app.navigator().go(Screen.DELIVERABLE_REVIEW, null)));
        needsNow.getChildren().setAll(NeedsNow.card(items,
                item -> app.navigator().go(item.screen(), item.param()), whenEmpty));
    }

    private void render(Loaded loaded) {
        renderNeedsNow(loaded);
        int awaiting = loaded.supervised().stream().mapToInt(SupervisedProjectResponse::awaitingReview).sum();
        long defences = loaded.supervised().stream().filter(SupervisedProjectResponse::needsDefence).count();
        stats.getChildren().setAll(
                Ui.stat(String.valueOf(loaded.pending().size()), "Proposals to evaluate"),
                Ui.stat(String.valueOf(loaded.supervised().size()), "Projects supervised"),
                Ui.stat(String.valueOf(awaiting), "Files to review"),
                Ui.stat(String.valueOf(defences), "Defences to schedule"));

        renderProjects(pending, loaded.pending(), "No proposals are waiting",
                "New proposals from your editions appear here.", "Review", Screen.PROPOSAL_REVIEW, true);
        renderSupervised(loaded.supervised());
        renderJuries(loaded.juries());
        Ui.show(inProgressCard, app.session().isAdmin());
        if (app.session().isAdmin()) {
            renderProjects(inProgress, loaded.inProgress(), "No project is in progress",
                    "Projects appear here once a supervisor is assigned.", "Open", Screen.PROJECT_STAFF, false);
        }
    }

    private void renderProjects(VBox target, List<ProjectResponse> projects, String emptyTitle, String emptyText,
                                String action, Screen screen, boolean showGroup) {
        target.getChildren().clear();
        if (projects.isEmpty()) {
            target.getChildren().add(Ui.emptyState(emptyTitle, emptyText));
            return;
        }
        TableView<ProjectResponse> table = new TableView<>(FXCollections.observableArrayList(projects));
        table.getColumns().add(Ui.textColumn("Project", 320, ProjectResponse::theme));
        table.getColumns().add(Ui.<ProjectResponse>nodeColumn("State", 170, p -> StatusBadge.of(p.state())));
        if (showGroup) {
            table.getColumns().add(Ui.textColumn("Group", 220, p -> p.members().stream()
                    .map(m -> m.fullName()).collect(java.util.stream.Collectors.joining(", "))));
        } else {
            table.getColumns().add(Ui.textColumn("Supervisor", 160,
                    p -> p.supervisor() == null ? Formats.EMPTY : p.supervisor().fullName()));
        }
        table.getColumns().add(Ui.textColumn("Updated", 130, p -> Formats.date(p.updatedAt())));
        table.getColumns().add(Ui.<ProjectResponse>nodeColumn("", 110,
                p -> Ui.button(action, "button-ghost", () -> app.navigator().go(screen, p.id()))));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Ui.fit(table);
        Tables.onOpen(table, p -> app.navigator().go(screen, p.id()));
        target.getChildren().add(table);
    }

    private void renderSupervised(List<SupervisedProjectResponse> list) {
        supervised.getChildren().clear();
        if (list.isEmpty()) {
            supervised.getChildren().add(Ui.emptyState("No supervised projects yet",
                    "When you approve a proposal as its supervisor, the project shows up here."));
            return;
        }
        TableView<SupervisedProjectResponse> table = new TableView<>(FXCollections.observableArrayList(list));
        table.setId("supervisedTable");
        table.getColumns().add(Ui.textColumn("Project", 280, s -> s.project().theme()));
        table.getColumns().add(Ui.<SupervisedProjectResponse>nodeColumn("State", 170, s -> StatusBadge.of(s.project().state())));
        table.getColumns().add(Ui.<SupervisedProjectResponse>nodeColumn("To do", 200, s -> {
            HBox box = new HBox(6);
            if (s.awaitingReview() > 0) {
                box.getChildren().add(StatusBadge.text(s.awaitingReview() + " to review", "warning"));
            }
            if (s.needsDefence()) {
                box.getChildren().add(StatusBadge.text("Schedule defence", "accent"));
            }
            if (box.getChildren().isEmpty()) {
                box.getChildren().add(Ui.label(Formats.EMPTY, "muted"));
            }
            return box;
        }));
        table.getColumns().add(Ui.<SupervisedProjectResponse>nodeColumn("", 280, s -> {
            HBox box = new HBox(6, Ui.button("Open", "button-ghost", () -> app.navigator().go(Screen.PROJECT_STAFF, s.project().id())));
            if (s.awaitingReview() > 0) {
                box.getChildren().add(Ui.button("Review files", "button-ghost", () -> app.navigator().go(Screen.DELIVERABLE_REVIEW, null)));
            }
            if (s.needsDefence()) {
                box.getChildren().add(Ui.button("Schedule", "button-primary",
                        () -> app.navigator().go(Screen.DEFENCE_SCHEDULING, s.project().id())));
            }
            return box;
        }));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Ui.fit(table);
        Tables.onOpen(table, s -> app.navigator().go(Screen.PROJECT_STAFF, s.project().id()));
        supervised.getChildren().add(table);
    }

    private void renderJuries(List<DefenceWithProjectResponse> list) {
        juries.getChildren().clear();
        if (list.isEmpty()) {
            juries.getChildren().add(Ui.emptyState("You are not on any jury",
                    "Defences where you sit on the jury are listed here, with the date and room."));
            return;
        }
        TableView<DefenceWithProjectResponse> table = new TableView<>(FXCollections.observableArrayList(list));
        table.setId("juryTable");
        table.getColumns().add(Ui.textColumn("Project", 300, d -> d.project().theme()));
        table.getColumns().add(Ui.textColumn("When", 170, d -> Formats.dateTime(d.defence().startsAt())));
        table.getColumns().add(Ui.textColumn("Room", 120, d -> d.defence().room()));
        table.getColumns().add(Ui.<DefenceWithProjectResponse>nodeColumn("State", 170, d -> StatusBadge.of(d.project().state())));
        table.getColumns().add(Ui.<DefenceWithProjectResponse>nodeColumn("", 120, d ->
                Ui.button("Open", "button-ghost", () -> app.navigator().go(Screen.PROJECT_STAFF, d.project().id()))));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Ui.fit(table);
        Tables.onOpen(table, d -> app.navigator().go(Screen.PROJECT_STAFF, d.project().id()));
        juries.getChildren().add(table);
    }
}
