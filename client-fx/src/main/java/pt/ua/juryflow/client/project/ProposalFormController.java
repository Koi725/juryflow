package pt.ua.juryflow.client.project;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.common.model.EditionResponse;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.project.model.CandidateResponse;
import pt.ua.juryflow.client.project.model.CreateProposalRequest;
import pt.ua.juryflow.client.project.model.ProjectService;
import pt.ua.juryflow.client.project.model.ProposalRequest;
import pt.ua.juryflow.client.project.model.ProposalValidation;
import pt.ua.juryflow.client.workflow.Ui;

/** Create a proposal, or edit and resubmit it after "changes requested" (param = the project id). */
public class ProposalFormController extends BaseController {

    private record Loaded(List<EditionResponse> editions, ProjectResponse current, ProjectResponse existing,
                          List<CandidateResponse> candidates) {
    }

    @FXML
    private Label title;
    @FXML
    private Label subtitle;
    @FXML
    private VBox blocked;
    @FXML
    private VBox reviewerComment;
    @FXML
    private Label reviewerText;
    @FXML
    private VBox form;
    @FXML
    private VBox editionField;
    @FXML
    private ComboBox<EditionResponse> edition;
    @FXML
    private Label editionError;
    @FXML
    private TextField theme;
    @FXML
    private Label themeError;
    @FXML
    private TextArea summary;
    @FXML
    private Label summaryCount;
    @FXML
    private Label summaryError;
    @FXML
    private VBox members;
    @FXML
    private Label noCandidates;
    @FXML
    private HBox addRow;
    @FXML
    private ComboBox<CandidateResponse> candidate;
    @FXML
    private Label membersError;
    @FXML
    private Button submitButton;

    private ProjectResponse existing;
    private final List<Long> memberIds = new ArrayList<>();
    private final Map<Long, String> names = new HashMap<>();
    private List<CandidateResponse> candidates = List.of();
    private String initialTheme = "";
    private String initialSummary = "";
    private List<Long> initialMembers = List.of();

    @FXML
    private void initialize() {
        edition.setConverter(new StringConverter<>() {
            @Override
            public String toString(EditionResponse e) {
                return e == null ? "" : e.label() + " - " + e.courseName();
            }

            @Override
            public EditionResponse fromString(String s) {
                return null;
            }
        });
        candidate.setConverter(new StringConverter<>() {
            @Override
            public String toString(CandidateResponse c) {
                return c == null ? "" : c.studentNumber() + " - " + c.fullName();
            }

            @Override
            public CandidateResponse fromString(String s) {
                return null;
            }
        });
        summary.textProperty().addListener((o, a, b) ->
                summaryCount.setText(b.length() + " / " + ProposalValidation.SUMMARY_MAX));
        summaryCount.setText("0 / " + ProposalValidation.SUMMARY_MAX);
        // Enter in the theme field submits; the summary keeps Enter for new lines.
        submitButton.setDefaultButton(true);
        // Escape cancels; with unsaved edits onCancel asks first.
        form.addEventHandler(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
                event.consume();
                onCancel();
            }
        });
        edition.valueProperty().addListener((o, a, b) -> {
            if (b != null && existing == null && a != b) {
                loadCandidates(b.id());
            }
        });
    }

    @Override
    public void onShow(Object param) {
        clearMessages();
        Long projectId = param instanceof Long id ? id : null;
        run(() -> {
            ProjectService projects = app.services().projects();
            List<EditionResponse> editions = app.services().editions().mine();
            ProjectResponse current = projects.currentProject();
            ProjectResponse project = projectId == null ? null : projects.get(projectId);
            Long editionId = project != null ? project.editionId() : editions.size() == 1 ? editions.get(0).id() : null;
            List<CandidateResponse> found = editionId == null || (project == null && current != null)
                    ? List.of() : projects.candidates(editionId);
            return new Loaded(editions, current, project, found);
        }, this::render);
    }

    private void render(Loaded loaded) {
        existing = loaded.existing();
        boolean editing = existing != null && existing.state() == WorkflowState.CHANGES_REQUESTED;
        boolean blockedByProject = !editing && loaded.current() != null;
        Ui.show(blocked, blockedByProject);
        Ui.show(form, !blockedByProject);
        if (blockedByProject) {
            return;
        }
        title.setText(editing ? "Edit and resubmit your proposal" : "Project proposal");
        submitButton.setText(editing ? "Resubmit proposal" : "Submit proposal");
        Ui.show(reviewerComment, editing && existing.reviewComment() != null);
        if (editing) {
            reviewerText.setText(existing.reviewComment());
            theme.setText(existing.theme());
            summary.setText(existing.summary());
        }
        edition.setItems(FXCollections.observableArrayList(loaded.editions()));
        Ui.show(editionField, !editing);
        if (!editing && loaded.editions().size() == 1) {
            edition.getSelectionModel().selectFirst();
        }
        memberIds.clear();
        names.clear();
        Long me = app.session().user().id();
        memberIds.add(me);
        names.put(me, app.session().user().fullName());
        if (editing) {
            existing.members().forEach(m -> {
                if (!memberIds.contains(m.id())) {
                    memberIds.add(m.id());
                }
                names.put(m.id(), m.fullName());
            });
        }
        setCandidates(loaded.candidates());
        initialTheme = text(theme);
        initialSummary = summary.getText() == null ? "" : summary.getText();
        initialMembers = List.copyOf(memberIds);
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText();
    }

    /** True when the person typed or changed something that Cancel would throw away. */
    boolean hasUnsavedChanges() {
        String summaryText = summary.getText() == null ? "" : summary.getText();
        return !text(theme).equals(initialTheme) || !summaryText.equals(initialSummary)
                || !memberIds.equals(initialMembers);
    }

    private void loadCandidates(Long editionId) {
        run(() -> app.services().projects().candidates(editionId), this::setCandidates);
    }

    private void setCandidates(List<CandidateResponse> found) {
        candidates = found;
        found.forEach(c -> names.put(c.id(), c.fullName()));
        refreshMembers();
    }

    private void refreshMembers() {
        members.getChildren().clear();
        Long me = app.session().user().id();
        for (Long id : memberIds) {
            Label name = Ui.label(names.getOrDefault(id, "Student " + id) + (id.equals(me) ? " (you)" : ""), "field-label");
            Region spacer = new Region();
            HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
            HBox row = new HBox(10, name, spacer);
            row.getStyleClass().add("history-item");
            row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            if (!id.equals(me)) {
                row.getChildren().add(Ui.button("Remove", "button-ghost", () -> {
                    memberIds.remove(id);
                    refreshMembers();
                }));
            }
            members.getChildren().add(row);
        }
        List<CandidateResponse> available = candidates.stream()
                .filter(c -> !memberIds.contains(c.id())).toList();
        candidate.setItems(FXCollections.observableArrayList(available));
        candidate.getSelectionModel().clearSelection();
        boolean canAdd = !available.isEmpty() && memberIds.size() < ProposalValidation.GROUP_MAX;
        Ui.show(addRow, canAdd);
        Ui.show(noCandidates, available.isEmpty());
    }

    @FXML
    private void onAdd() {
        CandidateResponse chosen = candidate.getValue();
        if (chosen != null && memberIds.size() < ProposalValidation.GROUP_MAX) {
            memberIds.add(chosen.id());
            refreshMembers();
        }
    }

    @FXML
    private void onSubmit() {
        if (isBusy()) {
            return;
        }
        clearMessages();
        Map<String, String> errors = new java.util.LinkedHashMap<>(
                ProposalValidation.validateProposal(theme.getText(), summary.getText(), memberIds));
        if (existing == null && edition.getValue() == null) {
            errors.put("edition", "Choose the edition");
        }
        showErrors(errors);
        if (!errors.isEmpty()) {
            return;
        }
        String themeText = theme.getText().trim();
        String summaryText = summary.getText().trim();
        List<Long> ids = List.copyOf(memberIds);
        if (existing != null) {
            run(() -> app.services().projects().updateProposal(existing.id(), new ProposalRequest(themeText, summaryText, ids)),
                    saved -> done("Proposal resubmitted. The professors will review it again."), this::failed);
        } else {
            long editionId = edition.getValue().id();
            run(() -> app.services().projects().createProposal(new CreateProposalRequest(editionId, themeText, summaryText, ids)),
                    saved -> done("Proposal submitted. You are notified when the professors decide."), this::failed);
        }
    }

    private void done(String message) {
        showSuccessOnNextScreen(message);
        app.navigator().go(Screen.PROJECT_DETAIL, null);
    }

    private void failed(pt.ua.juryflow.client.common.api.ApiException error) {
        if (!error.fieldErrors().isEmpty()) {
            Map<String, String> mapped = new HashMap<>(error.fieldErrors());
            if (mapped.containsKey("memberIds")) {
                mapped.put("members", mapped.get("memberIds"));
            }
            showErrors(mapped);
        }
        showError(error);
    }

    private void showErrors(Map<String, String> errors) {
        Ui.text(themeError, errors.get("theme"));
        Ui.text(summaryError, errors.get("summary"));
        Ui.text(membersError, errors.get("members"));
        Ui.text(editionError, errors.get("edition"));
    }

    @FXML
    private void onCancel() {
        if (form.isVisible() && hasUnsavedChanges() && !pt.ua.juryflow.client.common.ui.Dialogs.confirm(window(),
                "Discard your changes?", "What you typed in the proposal is not saved and will be lost.", "Discard")) {
            return;
        }
        app.navigator().goHome();
    }

    @FXML
    private void onOpenProject() {
        app.navigator().go(Screen.PROJECT_DETAIL, null);
    }
}
