package pt.ua.juryflow.client.deliverable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.FileSaver;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.deliverable.model.CommentResponse;
import pt.ua.juryflow.client.deliverable.model.DeliverableRowResponse;
import pt.ua.juryflow.client.deliverable.model.DeliverableValidation;
import pt.ua.juryflow.client.deliverable.model.SubmissionResponse;
import pt.ua.juryflow.client.deliverable.model.SubmissionStatus;
import pt.ua.juryflow.client.workflow.Ui;

/** The student uploads a PDF or ZIP for a milestone; a new upload replaces the file as a new version until it is acknowledged. */
public class DeliverableSubmissionController extends BaseController {

    private record Loaded(ProjectResponse project, List<DeliverableRowResponse> rows) {
    }

    @FXML
    private Label zoneHint;
    @FXML
    private Label subtitle;
    @FXML
    private VBox empty;
    @FXML
    private VBox body;
    @FXML
    private VBox lockedAlert;
    @FXML
    private Label lockedTitle;
    @FXML
    private Label lockedText;
    @FXML
    private ComboBox<DeliverableRowResponse> milestone;
    @FXML
    private Label deadline;
    @FXML
    private VBox current;
    @FXML
    private VBox formCard;
    @FXML
    private Label formTitle;
    @FXML
    private Button chooseButton;
    @FXML
    private Label fileName;
    @FXML
    private Label fileError;
    @FXML
    private TextArea notes;
    @FXML
    private Label notesCount;
    @FXML
    private Label notesError;
    @FXML
    private Button submitButton;
    @FXML
    private VBox comments;

    private static java.util.function.Function<javafx.stage.Window, java.io.File> picker =
            DeliverableSubmissionController::nativePicker;

    private ProjectResponse project;
    private Path chosen;
    private boolean reloading;

    @FXML
    private void initialize() {
        milestone.setConverter(new StringConverter<>() {
            @Override
            public String toString(DeliverableRowResponse row) {
                return row == null ? "" : row.milestone().name();
            }

            @Override
            public DeliverableRowResponse fromString(String text) {
                return null;
            }
        });
        milestone.valueProperty().addListener((o, a, b) -> {
            if (!reloading && b != null) {
                showRow(b);
            }
        });
        notes.textProperty().addListener((o, a, b) ->
                notesCount.setText(b.length() + " / " + DeliverableValidation.NOTES_MAX));
        notesCount.setText("0 / " + DeliverableValidation.NOTES_MAX);
    }

    @Override
    public void onShow(Object param) {
        zoneHint.setText(Ui.zoneHint().getText());
        clearMessages();
        Long milestoneId = param instanceof Long id ? id : null;
        load(milestoneId);
    }

    private void load(Long milestoneId) {
        run(() -> {
            ProjectResponse found = app.services().projects().currentProject();
            return found == null ? null : new Loaded(found, app.services().deliverables().list(found.id()));
        }, loaded -> render(loaded, milestoneId));
    }

    private void render(Loaded loaded, Long milestoneId) {
        Ui.show(empty, loaded == null);
        Ui.show(body, loaded != null);
        if (loaded == null) {
            subtitle.setText("");
            empty.getChildren().setAll(Ui.emptyState("You have no project yet",
                    "Deliverables belong to a project. Send a proposal first.",
                    Ui.button("Propose a project", "button-primary", () -> app.navigator().go(Screen.PROPOSAL_FORM, null))));
            return;
        }
        project = loaded.project();
        subtitle.setText(project.theme());
        reloading = true;
        milestone.setItems(FXCollections.observableArrayList(loaded.rows()));
        DeliverableRowResponse selected = loaded.rows().stream()
                .filter(r -> r.milestone().id().equals(milestoneId)).findFirst()
                .orElse(loaded.rows().isEmpty() ? null : loaded.rows().get(0));
        milestone.getSelectionModel().select(selected);
        reloading = false;
        if (selected == null) {
            body.getChildren().setAll(Ui.emptyState("No milestones yet",
                    "The administrator has not defined the milestones of this edition."));
            return;
        }
        showRow(selected);
    }

    private void showRow(DeliverableRowResponse row) {
        chosen = null;
        fileName.setText("No file chosen");
        notes.clear();
        Ui.text(fileError, null);
        Ui.text(notesError, null);
        deadline.setText("Deadline: " + Formats.dateTime(row.milestone().deadline())
                + (row.milestone().description() == null ? "" : " - " + row.milestone().description()));
        renderCurrent(row.submission());
        renderComments(row.submission());

        boolean open = project.state() == WorkflowState.SUPERVISOR_ASSIGNED || project.state() == WorkflowState.IN_PROGRESS;
        boolean acknowledged = row.submission() != null && row.submission().status() == SubmissionStatus.ACKNOWLEDGED;
        boolean locked = !open || acknowledged;
        Ui.show(lockedAlert, locked);
        if (acknowledged) {
            lockedTitle.setText("Acknowledged by your supervisor");
            lockedText.setText("This deliverable was acknowledged. It can no longer be replaced.");
        } else if (!open) {
            lockedTitle.setText("Deliverables are closed for this project");
            lockedText.setText("Files are accepted when a supervisor is assigned and while the project is in progress. "
                    + "Your project is now \"" + StatusBadge.of(project.state()).getText() + "\".");
        }
        formCard.setDisable(locked);
        Ui.show(formCard, !locked);
        formTitle.setText(row.submission() == null ? "New file" : "Replace the file (a new version)");
        submitButton.setText(row.submission() == null ? "Submit" : "Submit new version");
    }

    private void renderCurrent(SubmissionResponse s) {
        current.getChildren().clear();
        if (s == null) {
            current.getChildren().add(Ui.label("Nothing submitted for this milestone yet.", "muted"));
            return;
        }
        HBox badges = new HBox(6, StatusBadge.text("Version " + s.version(), "accent"),
                s.status() == SubmissionStatus.ACKNOWLEDGED ? StatusBadge.text("Acknowledged", "success")
                        : StatusBadge.text("Submitted", "neutral"));
        if (s.late()) {
            badges.getChildren().add(StatusBadge.text("Late", "warning"));
        }
        Button download = Ui.button("Download current file", "button-ghost", () -> download(s));
        current.getChildren().addAll(Ui.label("Current file", "field-label"), badges,
                Ui.label(s.fileName() + " (" + Formats.fileSize(s.sizeBytes()) + ") submitted "
                        + Formats.dateTime(s.submittedAt()) + (s.submittedBy() == null ? "" : " by " + s.submittedBy().fullName())),
                s.notes() == null || s.notes().isBlank() ? new Label() : Ui.label("Notes: " + s.notes(), "muted"),
                download);
    }

    private void renderComments(SubmissionResponse s) {
        comments.getChildren().clear();
        List<CommentResponse> list = s == null || s.comments() == null ? List.of() : s.comments();
        if (list.isEmpty()) {
            comments.getChildren().add(Ui.label("No comments yet.", "muted"));
            return;
        }
        for (CommentResponse c : list) {
            VBox item = new VBox(Ui.label((c.author() == null ? "Supervisor" : c.author().fullName()) + " - "
                    + Formats.dateTime(c.at()), "field-label"), Ui.label(c.text()));
            item.getStyleClass().add("history-item");
            comments.getChildren().add(item);
        }
    }

    private void download(SubmissionResponse s) {
        run(() -> app.services().deliverables().download(s.id()), file -> {
            if (FileSaver.save(window(), file).isPresent()) {
                showSuccess("Saved " + file.fileName() + ".");
            }
        });
    }

    @FXML
    private void onChoose() {
        java.io.File file = picker.apply(window());
        if (file != null) {
            choose(file.toPath());
        }
    }

    /** Replaces the native file dialog (tests cannot drive it). */
    public static void usePicker(java.util.function.Function<javafx.stage.Window, java.io.File> custom) {
        picker = custom == null ? DeliverableSubmissionController::nativePicker : custom;
    }

    private static java.io.File nativePicker(javafx.stage.Window owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose the deliverable");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF or ZIP", "*.pdf", "*.zip"));
        return chooser.showOpenDialog(owner);
    }

    private void choose(Path file) {
        chosen = file;
        fileName.setText(file.getFileName().toString());
        Ui.text(fileError, null);
    }

    @FXML
    private void onSubmit() {
        DeliverableRowResponse row = milestone.getValue();
        if (row == null || isBusy()) {
            return;
        }
        clearMessages();
        long size = 0;
        if (chosen != null) {
            try {
                size = Files.size(chosen);
            } catch (java.io.IOException e) {
                size = 0;
            }
        }
        Map<String, String> errors = DeliverableValidation.validateSubmission(
                chosen == null ? "" : chosen.getFileName().toString(), size, notes.getText());
        Ui.text(fileError, errors.get("file"));
        Ui.text(notesError, errors.get("notes"));
        if (!errors.isEmpty()) {
            return;
        }
        Path file = chosen;
        String text = notes.getText();
        long milestoneId = row.milestone().id();
        run(() -> app.services().deliverables().upload(project.id(), milestoneId, file, text), saved -> {
            load(milestoneId);
            showSuccess("Version " + saved.version() + " of " + row.milestone().name() + " was submitted.");
        }, this::uploadFailed);
    }

    private void uploadFailed(ApiException error) {
        showError(error);
        if ("PROJECT_NOT_OPEN".equals(error.code()) || "ALREADY_ACKNOWLEDGED".equals(error.code())) {
            DeliverableRowResponse row = milestone.getValue();
            load(row == null ? null : row.milestone().id());
        }
    }
}
