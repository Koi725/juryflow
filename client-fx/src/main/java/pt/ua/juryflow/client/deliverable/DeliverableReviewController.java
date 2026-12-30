package pt.ua.juryflow.client.deliverable;

import java.util.List;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.FileSaver;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.deliverable.model.CommentResponse;
import pt.ua.juryflow.client.deliverable.model.DeliverableValidation;
import pt.ua.juryflow.client.deliverable.model.ReviewItemResponse;
import pt.ua.juryflow.client.deliverable.model.SubmissionResponse;
import pt.ua.juryflow.client.deliverable.model.SubmissionStatus;
import pt.ua.juryflow.client.workflow.Ui;

/** The supervisor's review: the list of files waiting (param null) or one file (param = submission id). */
public class DeliverableReviewController extends BaseController {

    @FXML
    private Label zoneHint;
    @FXML
    private Label title;
    @FXML
    private Label subtitle;
    @FXML
    private VBox listPane;
    @FXML
    private VBox awaiting;
    @FXML
    private VBox detailPane;
    @FXML
    private VBox supersededAlert;
    @FXML
    private HBox badges;
    @FXML
    private Label fileInfo;
    @FXML
    private Label notes;
    @FXML
    private Button downloadButton;
    @FXML
    private Button acknowledgeButton;
    @FXML
    private VBox comments;
    @FXML
    private VBox commentForm;
    @FXML
    private TextArea comment;
    @FXML
    private Label commentError;
    @FXML
    private Button commentButton;

    private ReviewItemResponse item;

    @FXML
    private void initialize() {
        // Nothing to send until something is written.
        commentButton.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                () -> comment.getText() == null || comment.getText().isBlank(), comment.textProperty()));
    }

    @Override
    public void onShow(Object param) {
        zoneHint.setText(Ui.zoneHint().getText());
        clearMessages();
        if (param instanceof Long id) {
            openSubmission(id);
        } else {
            openList();
        }
    }

    private void openList() {
        title.setText("Deliverable review");
        subtitle.setText("Files from the projects you supervise that are waiting for you.");
        Ui.show(listPane, true);
        Ui.show(detailPane, false);
        run(() -> app.services().deliverables().awaitingReview(), this::renderList);
    }

    private void renderList(List<ReviewItemResponse> items) {
        awaiting.getChildren().clear();
        TableView<ReviewItemResponse> table = new TableView<>();
        table.setId("awaitingTable");
        table.setFixedCellSize(38);
        Tables.empty(table, "Nothing to review",
                "When a group uploads a file for a project you supervise, it shows up here.");
        table.getColumns().add(Tables.sortableColumn("Project", 240, i -> i.project().theme()));
        table.getColumns().add(Tables.sortableColumn("Milestone", 160, i -> i.milestone().name()));
        table.getColumns().add(Tables.sortableColumn("Version", 80, i -> String.valueOf(i.submission().version())));
        table.getColumns().add(Tables.sortableDateTimeColumn("Submitted", 160, i -> i.submission().submittedAt()));
        table.getColumns().add(Ui.<ReviewItemResponse>nodeColumn("", 140, i -> {
            HBox box = new HBox(6);
            if (i.submission().late()) {
                box.getChildren().add(StatusBadge.text("Late", "warning"));
            }
            box.getChildren().add(Ui.button("Review", "button-primary",
                    () -> app.navigator().go(Screen.DELIVERABLE_REVIEW, i.submission().id())));
            return box;
        }));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Tables.fit(table);
        ScreenKit.fill(table, items);
        awaiting.getChildren().add(table);
    }

    private void openSubmission(long id) {
        run(() -> app.services().deliverables().review(id), loaded -> {
            item = loaded;
            renderDetail(loaded.submission(), false);
        }, error -> {
            showError(error);
            openList();
        });
    }

    private void renderDetail(SubmissionResponse s, boolean superseded) {
        Ui.show(listPane, false);
        Ui.show(detailPane, true);
        title.setText(item.milestone().name());
        subtitle.setText(item.project().theme());
        Ui.show(supersededAlert, superseded);
        badges.getChildren().setAll(StatusBadge.text("Version " + s.version(), "accent"),
                s.status() == SubmissionStatus.ACKNOWLEDGED ? StatusBadge.text("Acknowledged", "success")
                        : StatusBadge.text("Waiting for review", "neutral"));
        if (s.late()) {
            badges.getChildren().add(StatusBadge.text("Late", "warning"));
        }
        fileInfo.setText(s.fileName() + " (" + Formats.fileSize(s.sizeBytes()) + ") submitted "
                + Formats.dateTime(s.submittedAt()) + (s.submittedBy() == null ? "" : " by " + s.submittedBy().fullName()));
        Ui.text(notes, s.notes() == null || s.notes().isBlank() ? null : "Notes: " + s.notes());
        boolean closed = superseded || s.status() == SubmissionStatus.ACKNOWLEDGED;
        acknowledgeButton.setDisable(closed);
        Ui.show(commentForm, !superseded);
        comments.getChildren().clear();
        List<CommentResponse> list = s.comments() == null ? List.of() : s.comments();
        if (list.isEmpty()) {
            comments.getChildren().add(Ui.label("No comments yet.", "muted"));
        }
        for (CommentResponse c : list) {
            VBox entry = new VBox(Ui.label((c.author() == null ? "Supervisor" : c.author().fullName()) + " - "
                    + Formats.dateTime(c.at()), "field-label"), Ui.label(c.text()));
            entry.getStyleClass().add("history-item");
            comments.getChildren().add(entry);
        }
    }

    @FXML
    private void onDownload() {
        long id = item.submission().id();
        run(() -> app.services().deliverables().download(id), file -> {
            if (FileSaver.save(window(), file).isPresent()) {
                showSuccess("Saved " + file.fileName() + ".");
            }
        });
    }

    @FXML
    private void onAcknowledge() {
        if (isBusy() || !Dialogs.confirm(window(), "Acknowledge the deliverable",
                "After this the group can no longer replace the file. Acknowledge it?", "Acknowledge")) {
            return;
        }
        long id = item.submission().id();
        run(() -> app.services().deliverables().acknowledge(id), saved -> {
            item = new ReviewItemResponse(item.project(), item.milestone(), saved);
            renderDetail(saved, false);
            showSuccess("The deliverable was acknowledged.");
        }, this::failed);
    }

    @FXML
    private void onComment() {
        if (isBusy()) {
            return;
        }
        clearMessages();
        String text = comment.getText() == null ? "" : comment.getText().trim();
        var errors = DeliverableValidation.validateComment(text);
        Ui.text(commentError, errors.get("comment"));
        if (!errors.isEmpty()) {
            return;
        }
        long id = item.submission().id();
        run(() -> app.services().deliverables().comment(id, text), saved -> {
            item = new ReviewItemResponse(item.project(), item.milestone(), saved);
            comment.clear();
            renderDetail(saved, false);
            showSuccess("Comment sent.");
        }, this::failed);
    }

    /** A 409 SUPERSEDED means the group uploaded a newer version meanwhile. */
    private void failed(ApiException error) {
        showError(error);
        if ("SUPERSEDED".equals(error.code())) {
            renderDetail(item.submission(), true);
        }
    }

    @FXML
    private void onBack() {
        app.navigator().go(Screen.DELIVERABLE_REVIEW, null);
    }
}
