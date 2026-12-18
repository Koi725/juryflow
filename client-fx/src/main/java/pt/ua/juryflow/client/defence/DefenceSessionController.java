package pt.ua.juryflow.client.defence;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.defence.model.DefenceValidation;
import pt.ua.juryflow.client.defence.model.DefenceWithProjectResponse;
import pt.ua.juryflow.client.defence.model.SessionRequest;
import pt.ua.juryflow.client.defence.model.SessionResponse;

/** Attendance, time used and behaviour notes of a defence; saving and closing the session. */
public class DefenceSessionController extends BaseController {

    private record Loaded(SessionResponse session, String title) {
    }

    @FXML private VBox pickerBox;
    @FXML private VBox sessionBox;
    @FXML private Label projectTitle;
    @FXML private Label closedBadge;
    @FXML private VBox closedNotice;
    @FXML private VBox attendanceBox;
    @FXML private Label attendanceError;
    @FXML private VBox timesBox;
    @FXML private VBox notesBox;
    @FXML private Button saveButton;
    @FXML private Button closeButton;
    @FXML private Button gradeButton;

    private Long projectId;
    private SessionResponse session;
    private final List<CheckBox> presence = new ArrayList<>();
    private final List<TextField> used = new ArrayList<>();
    private final List<TextArea> notes = new ArrayList<>();

    @Override
    public void onShow(Object param) {
        if (param instanceof Long id) {
            projectId = id;
            load();
            return;
        }
        ScreenKit.setShown(pickerBox, true);
        run(() -> app.services().defences().jury(), defences -> ProjectPicker.fill(pickerBox,
                defences.stream().filter(d -> d.project() == null || d.project().state() == WorkflowState.DEFENCE_SCHEDULED
                        || d.project().state() == WorkflowState.DEFENDED).toList(),
                "Open record", id -> app.navigator().go(Screen.DEFENCE_SESSION, id),
                "No session to record", "A session record opens for a defence you sit on once it is scheduled."));
    }

    private void load() {
        run(() -> {
            SessionResponse loaded = app.services().defences().session(projectId);
            String title = "Project " + projectId;
            try {
                for (DefenceWithProjectResponse d : app.services().defences().jury()) {
                    if (d.defence().projectId().equals(projectId) && d.project() != null) {
                        title = d.project().theme();
                    }
                }
            } catch (ApiException ignored) {
                // The title is a nicety.
            }
            return new Loaded(loaded, title);
        }, loaded -> {
            session = loaded.session();
            render(loaded.title());
        });
    }

    private void render(String title) {
        ScreenKit.setShown(sessionBox, true);
        projectTitle.setText(title);
        boolean closed = session.closed();
        closedBadge.getStyleClass().removeIf(s -> s.startsWith("badge"));
        closedBadge.getStyleClass().addAll("badge", closed ? "badge-success" : "badge-accent");
        closedBadge.setText(closed ? "Closed" : "Open");
        ScreenKit.setShown(closedNotice, closed);
        saveButton.setDisable(closed);
        closeButton.setDisable(closed);
        ScreenKit.setShown(gradeButton, closed);
        ScreenKit.fieldError(attendanceError, "");

        presence.clear();
        used.clear();
        notes.clear();
        attendanceBox.getChildren().clear();
        for (SessionResponse.Attendance a : session.attendance()) {
            CheckBox box = new CheckBox(a.person().fullName());
            box.setId("present-" + a.person().id() + "-" + a.role());
            box.setSelected(a.present());
            box.setDisable(closed);
            presence.add(box);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(10, box, spacer, StatusBadge.text(label(a.role().name()), "neutral"));
            row.setAlignment(Pos.CENTER_LEFT);
            attendanceBox.getChildren().add(row);
        }
        timesBox.getChildren().clear();
        for (int i = 0; i < session.times().size(); i++) {
            SessionResponse.Time t = session.times().get(i);
            TextField field = new TextField(String.valueOf(t.usedMin()));
            field.setId("used-" + i);
            field.getStyleClass().add("score-input");
            field.setEditable(!closed);
            used.add(field);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(12, ScreenKit.label(t.party()), spacer,
                    ScreenKit.label("planned " + t.plannedMin() + " min", "muted"), field);
            row.setAlignment(Pos.CENTER_LEFT);
            timesBox.getChildren().add(row);
        }
        notesBox.getChildren().clear();
        for (SessionResponse.Behaviour b : session.behaviour()) {
            TextArea area = new TextArea(b.note() == null ? "" : b.note());
            area.setId("note-" + b.student().id());
            area.setPrefRowCount(2);
            area.setWrapText(true);
            area.setEditable(!closed);
            area.setPromptText("Optional note about " + b.student().fullName());
            notes.add(area);
            VBox field = new VBox(ScreenKit.label(b.student().fullName(), "field-label"), area);
            field.getStyleClass().add("field");
            notesBox.getChildren().add(field);
        }
    }

    private static String label(String role) {
        return role.charAt(0) + role.substring(1).toLowerCase();
    }

    private SessionRequest collect() {
        List<SessionRequest.Attendance> attendance = new ArrayList<>();
        for (int i = 0; i < presence.size(); i++) {
            SessionResponse.Attendance a = session.attendance().get(i);
            attendance.add(new SessionRequest.Attendance(a.person().id(), a.role(), presence.get(i).isSelected()));
        }
        List<SessionRequest.Time> times = new ArrayList<>();
        for (int i = 0; i < used.size(); i++) {
            SessionResponse.Time t = session.times().get(i);
            times.add(new SessionRequest.Time(t.party(), t.plannedMin(), minutes(used.get(i))));
        }
        List<SessionRequest.Behaviour> behaviour = new ArrayList<>();
        for (int i = 0; i < notes.size(); i++) {
            behaviour.add(new SessionRequest.Behaviour(session.behaviour().get(i).student().id(), notes.get(i).getText()));
        }
        return new SessionRequest(attendance, times, behaviour);
    }

    private static int minutes(TextField field) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Marks what is wrong; true when the record can be sent. */
    private boolean check(SessionRequest request, boolean closing) {
        Map<String, String> errors = new LinkedHashMap<>(closing ? DefenceValidation.validateClosing(request)
                : DefenceValidation.validateSession(request));
        for (int i = 0; i < used.size(); i++) {
            used.get(i).getStyleClass().remove("invalid");
            if (errors.containsKey("time-" + i)) {
                used.get(i).getStyleClass().add("invalid");
            }
        }
        for (int i = 0; i < notes.size(); i++) {
            notes.get(i).getStyleClass().remove("invalid");
            if (errors.containsKey("note-" + i)) {
                notes.get(i).getStyleClass().add("invalid");
            }
        }
        ScreenKit.fieldError(attendanceError, errors.get("attendance"));
        if (errors.isEmpty()) {
            return true;
        }
        showError(errors.containsKey("attendance") ? errors.get("attendance")
                : "Check the highlighted fields: time is a whole number of minutes (0 to 600), notes up to 1000 characters.");
        return false;
    }

    @FXML
    private void onSave() {
        SessionRequest request = collect();
        if (isBusy() || !check(request, false)) {
            return;
        }
        run(() -> app.services().defences().saveSession(projectId, request), saved -> {
            session = saved;
            showSuccess("Session record saved.");
        });
    }

    @FXML
    private void onClose() {
        SessionRequest request = collect();
        if (isBusy() || !check(request, true)) {
            return;
        }
        if (!Dialogs.confirm(window(), "Close the session?",
                "Closing the session records the defence as held and opens the grading. The record cannot be changed afterwards.",
                "Close session")) {
            return;
        }
        run(() -> app.services().defences().closeSession(projectId, request), closed -> {
            session = closed;
            showSuccess("Session closed. The jury can now grade.");
            render(projectTitle.getText());
        });
    }

    @FXML
    private void onGrade() {
        app.navigator().go(Screen.GRADING_SHEET, projectId);
    }
}
