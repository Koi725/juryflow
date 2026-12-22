package pt.ua.juryflow.client.defence;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.project.model.SupervisedProjectResponse;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.defence.model.DefenceResponse;
import pt.ua.juryflow.client.defence.model.DefenceValidation;
import pt.ua.juryflow.client.defence.model.DefenceWithProjectResponse;
import pt.ua.juryflow.client.defence.model.ScheduleDefenceRequest;

/** Schedules or reschedules a defence: date and time in UTC, room, duration and exactly three jury members. */
public class DefenceSchedulingController extends BaseController {

    private record Loaded(List<UserResponse> professors, List<DefenceWithProjectResponse> defences, DefenceResponse current,
                          List<ProjectResponse> ready, ProjectResponse project) {
    }

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final java.time.ZoneId ZONE = java.time.ZoneId.systemDefault();

    @FXML private VBox formCard;
    @FXML private Label formTitle;
    @FXML private Label zoneHint;
    @FXML private DatePicker datePicker;
    @FXML private TextField timeField;
    @FXML private TextField durationField;
    @FXML private TextField roomField;
    @FXML private ComboBox<UserResponse> jury1;
    @FXML private ComboBox<UserResponse> jury2;
    @FXML private ComboBox<UserResponse> jury3;
    @FXML private Label dateError;
    @FXML private Label timeError;
    @FXML private Label durationError;
    @FXML private Label roomError;
    @FXML private Label juryError;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;
    @FXML private TableView<DefenceWithProjectResponse> overview;
    @FXML private VBox readyBox;

    private Long projectId;
    private List<UserResponse> professors = List.of();
    private boolean rescheduling;

    @FXML
    private void initialize() {
        // Enter saves the form, Escape closes it.
        saveButton.setDefaultButton(true);
        cancelButton.setCancelButton(true);
    }

    @Override
    public void onShow(Object param) {
        ScreenKit.isoDates(datePicker);
        zoneHint.setText("Times are in " + ZONE.getId() + " (your computer's time zone). The server stores them in UTC.");
        ScreenKit.fit(overview);
        projectId = param instanceof Long id ? id : null;
        setupOverview();
        for (ComboBox<UserResponse> combo : List.of(jury1, jury2, jury3)) {
            combo.setConverter(new StringConverter<>() {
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
        load();
    }

    private void setupOverview() {
        overview.getColumns().setAll(
                Tables.dateTimeColumn("Date", 170, d -> d.defence().startsAt()),
                ScreenKit.column("Project", 280, d -> d.project() == null ? "Project " + d.defence().projectId() : d.project().theme()),
                ScreenKit.column("Room", 120, d -> d.defence().room()),
                ScreenKit.column("Jury", 320, d -> d.defence().jury().stream().map(PersonRef::fullName).collect(Collectors.joining(", "))),
                stateColumn());
        ScreenKit.placeholder(overview, "No defence has been scheduled", "Pick a project from the ready list above to schedule its first defence.");
        overview.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now != null && !isBusy()) {
                if (!canReschedule(now)) {
                    showInfo("This defence is no longer open for changes: the project is past the scheduled stage.");
                    ScreenKit.setShown(formCard, false);
                    return;
                }
                projectId = now.defence().projectId();
                fillForm(now.defence(), now.project() == null ? "Project " + projectId : now.project().theme());
            }
        });
    }

    private static boolean canReschedule(DefenceWithProjectResponse item) {
        return item.project() == null || item.project().state() == null || item.project().state() == WorkflowState.DEFENCE_SCHEDULED;
    }

    private TableColumn<DefenceWithProjectResponse, DefenceWithProjectResponse> stateColumn() {
        TableColumn<DefenceWithProjectResponse, DefenceWithProjectResponse> column = new TableColumn<>("State");
        column.setPrefWidth(190);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue()));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(DefenceWithProjectResponse item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.project() == null || item.project().state() == null) {
                    setGraphic(null);
                    setText(empty || item == null ? null : Formats.EMPTY);
                    return;
                }
                setText(null);
                setGraphic(pt.ua.juryflow.client.common.ui.StatusBadge.of(item.project().state()));
            }
        });
        return column;
    }

    private void load() {
        load(overview, () -> {
            List<UserResponse> list = app.services().professors().listActive();
            List<DefenceWithProjectResponse> all = app.services().defences().all();
            DefenceResponse current = projectId == null ? null : app.services().defences().get(projectId).orElse(null);
            Map<Long, ProjectResponse> ready = new java.util.LinkedHashMap<>();
            for (SupervisedProjectResponse supervised : app.services().projects().supervised()) {
                if (supervised.needsDefence()) {
                    ready.put(supervised.project().id(), supervised.project());
                }
            }
            if (app.session().isAdmin()) {
                for (ProjectResponse project : app.services().projects().list(WorkflowState.FINAL_SUBMITTED)) {
                    ready.putIfAbsent(project.id(), project);
                }
            }
            ProjectResponse project = null;
            if (projectId != null) {
                try {
                    project = app.services().projects().get(projectId);
                } catch (ApiException ignored) {
                    // The title falls back to the id.
                }
            }
            return new Loaded(list, all, current, new ArrayList<>(ready.values()), project);
        }, loaded -> {
            showReady(loaded.ready());
            professors = loaded.professors();
            for (ComboBox<UserResponse> combo : List.of(jury1, jury2, jury3)) {
                combo.setItems(FXCollections.observableArrayList(professors));
            }
            ScreenKit.fill(overview, loaded.defences());
            boolean open = loaded.project() == null || loaded.project().state() == WorkflowState.FINAL_SUBMITTED
                    || loaded.project().state() == WorkflowState.DEFENCE_SCHEDULED;
            if (projectId != null && !open) {
                ScreenKit.setShown(formCard, false);
                showInfo(loaded.project().theme() + " cannot be scheduled any more: its defence has taken place or the project is not ready.");
            } else if (projectId != null) {
                String title = loaded.project() != null ? loaded.project().theme()
                        : loaded.defences().stream().filter(d -> d.defence().projectId().equals(projectId)
                        && d.project() != null).map(d -> d.project().theme()).findFirst().orElse("Project " + projectId);
                fillForm(loaded.current(), title);
            } else {
                ScreenKit.setShown(formCard, false);
            }
        }, this::load);
    }

    private void showReady(List<ProjectResponse> ready) {
        readyBox.getChildren().clear();
        if (ready.isEmpty()) {
            readyBox.getChildren().add(ScreenKit.emptyState("No project is ready for a defence",
                    "A project shows up here once its final work is submitted and it has no defence yet."));
            return;
        }
        for (ProjectResponse project : ready) {
            VBox text = new VBox(2, ScreenKit.label(project.theme(), "card-title"),
                    ScreenKit.label(project.supervisor() == null ? "No supervisor" : "Supervisor: " + project.supervisor().fullName(), "muted"));
            javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
            javafx.scene.layout.HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
            Button pick = new Button("Schedule");
            pick.setId("ready-" + project.id());
            pick.getStyleClass().add("button");
            pick.setOnAction(e -> {
                projectId = project.id();
                overview.getSelectionModel().clearSelection();
                fillForm(null, project.theme());
            });
            javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(12, text, spacer,
                    pt.ua.juryflow.client.common.ui.StatusBadge.of(project.state()), pick);
            row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            row.getStyleClass().add("pick-row");
            readyBox.getChildren().add(row);
        }
    }

    private void fillForm(DefenceResponse current, String title) {
        ScreenKit.setShown(formCard, true);
        clearErrors();
        rescheduling = current != null;
        formTitle.setText((rescheduling ? "Reschedule - " : "Schedule - ") + title);
        if (current == null) {
            datePicker.setValue(null);
            timeField.clear();
            roomField.clear();
            durationField.setText("60");
            for (ComboBox<UserResponse> combo : List.of(jury1, jury2, jury3)) {
                combo.setValue(null);
            }
            return;
        }
        datePicker.setValue(current.startsAt().atZone(ZONE).toLocalDate());
        timeField.setText(TIME.format(current.startsAt().atZone(ZONE)));
        roomField.setText(current.room());
        durationField.setText(String.valueOf(current.durationMin()));
        List<ComboBox<UserResponse>> combos = List.of(jury1, jury2, jury3);
        for (int i = 0; i < combos.size(); i++) {
            Long id = i < current.jury().size() ? current.jury().get(i).id() : null;
            combos.get(i).setValue(professors.stream().filter(p -> p.id().equals(id)).findFirst().orElse(null));
        }
    }

    private void clearErrors() {
        for (Label label : List.of(dateError, timeError, durationError, roomError, juryError)) {
            ScreenKit.fieldError(label, "");
        }
    }

    private ScheduleDefenceRequest collect() {
        LocalDate date = datePicker.getValue();
        int duration;
        try {
            duration = Integer.parseInt(durationField.getText().trim());
        } catch (NumberFormatException e) {
            duration = -1;
        }
        List<Long> jury = new ArrayList<>();
        for (ComboBox<UserResponse> combo : List.of(jury1, jury2, jury3)) {
            jury.add(combo.getValue() == null ? null : combo.getValue().id());
        }
        String localDate = date == null ? "" : date.toString();
        String localTime = timeField.getText() == null ? "" : timeField.getText().trim();
        String[] utc = DefenceValidation.toUtc(localDate, localTime, ZONE);
        return new ScheduleDefenceRequest(utc == null ? localDate : utc[0], utc == null ? localTime : utc[1],
                roomField.getText() == null ? "" : roomField.getText().trim(), duration, jury);
    }

    private void show(Map<String, String> errors) {
        clearErrors();
        ScreenKit.fieldError(dateError, errors.get("date"));
        ScreenKit.fieldError(timeError, errors.get("time"));
        ScreenKit.fieldError(durationError, errors.get("durationMin"));
        ScreenKit.fieldError(roomError, errors.get("room"));
        ScreenKit.fieldError(juryError, errors.get("jury"));
    }

    @FXML
    private void onSave() {
        if (isBusy() || projectId == null) {
            return;
        }
        ScheduleDefenceRequest request = collect();
        Map<String, String> errors = DefenceValidation.validateSchedule(request, Instant.now());
        show(errors);
        if (!errors.isEmpty()) {
            return;
        }
        boolean wasReschedule = rescheduling;
        run(() -> app.services().defences().schedule(projectId, request), saved -> {
            showSuccess(wasReschedule ? "Defence rescheduled." : "Defence scheduled. The project history was updated.");
            load();
        }, (ApiException error) -> {
            if (!error.fieldErrors().isEmpty()) {
                Map<String, String> fields = new java.util.HashMap<>(error.fieldErrors());
                fields.putIfAbsent("jury", fields.get("juryIds"));
                show(fields);
            }
            showError(error);
        });
    }

    @FXML
    private void onCancel() {
        clearErrors();
        projectId = null;
        overview.getSelectionModel().clearSelection();
        ScreenKit.setShown(formCard, false);
    }
}
