package pt.ua.juryflow.client.admin;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.admin.model.AdminValidation;
import pt.ua.juryflow.client.admin.model.CourseRequest;
import pt.ua.juryflow.client.admin.model.CriteriaReplaceRequest;
import pt.ua.juryflow.client.admin.model.CriteriaResponse;
import pt.ua.juryflow.client.admin.model.CriterionRequest;
import pt.ua.juryflow.client.admin.model.CriterionResponse;
import pt.ua.juryflow.client.admin.model.EditionRequest;
import pt.ua.juryflow.client.admin.model.MilestoneRequest;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.CourseResponse;
import pt.ua.juryflow.client.common.model.EditionResponse;
import pt.ua.juryflow.client.common.model.MilestoneResponse;
import pt.ua.juryflow.client.common.model.MilestoneType;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.defence.model.DefenceValidation;

/** Courses, editions, milestones and the grading criteria editor (read-only once the criteria are locked). */
public class EditionAdminController extends BaseController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final ZoneId ZONE = ZoneId.systemDefault();

    @FXML private TableView<CourseResponse> coursesTable;
    @FXML private TextField courseCode;
    @FXML private TextField courseName;
    @FXML private Label courseCodeError;
    @FXML private Label courseNameError;
    @FXML private Button courseSaveButton;
    @FXML private Label editionsTitle;
    @FXML private TableView<EditionResponse> editionsTable;
    @FXML private TextField yearField;
    @FXML private Label yearError;
    @FXML private Button editionSaveButton;
    @FXML private Button editionDeleteButton;
    @FXML private VBox editionCard;
    @FXML private Label editionCardTitle;
    @FXML private TableView<MilestoneResponse> milestonesTable;
    @FXML private TextField milestoneName;
    @FXML private DatePicker milestoneDate;
    @FXML private TextField milestoneTime;
    @FXML private ComboBox<MilestoneType> milestoneType;
    @FXML private TextField milestoneDescription;
    @FXML private Label zoneHint;
    @FXML private Label milestoneNameError;
    @FXML private Label milestoneDeadlineError;
    @FXML private Label milestoneTypeError;
    @FXML private Button milestoneSaveButton;
    @FXML private Button milestoneDeleteButton;
    @FXML private VBox lockedNotice;
    @FXML private VBox criteriaRows;
    @FXML private Label totalLabel;
    @FXML private Label criteriaError;
    @FXML private Button addCriterionButton;
    @FXML private Button saveCriteriaButton;

    private CourseResponse course;
    private EditionResponse edition;
    private List<EditionResponse> editions = List.of();
    private List<CourseResponse> courses = List.of();
    private List<MilestoneResponse> milestones = List.of();
    private boolean locked;
    private final List<CriterionRow> rows = new ArrayList<>();
    private FormGuard courseForm;
    private FormGuard editionForm;
    private FormGuard milestoneForm;

    /** One editable line of the criteria editor. */
    private final class CriterionRow {
        final TextField name = new TextField();
        final TextField weight = new TextField();
        final TextField min = new TextField();
        final TextField max = new TextField();
        final Button remove = new Button("Remove");
        final HBox box;

        CriterionRow(int index, String n, String w, String lo, String hi) {
            name.setText(n);
            weight.setText(w);
            min.setText(lo);
            max.setText(hi);
            name.setId("crit-name-" + index);
            weight.setId("crit-weight-" + index);
            min.setId("crit-min-" + index);
            max.setId("crit-max-" + index);
            remove.setId("crit-remove-" + index);
            name.setPromptText("Criterion name");
            weight.setPromptText("Weight %");
            min.setPromptText("Min");
            max.setPromptText("Max");
            weight.setPrefWidth(90);
            min.setPrefWidth(80);
            max.setPrefWidth(80);
            remove.getStyleClass().add("button-ghost");
            remove.setOnAction(e -> {
                rows.remove(this);
                rebuildRows();
            });
            for (TextField f : List.of(name, weight, min, max)) {
                f.setEditable(!locked);
                f.textProperty().addListener((obs, old, now) -> updateTotal());
                f.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
                    if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                        e.consume();
                        onSaveCriteria();
                    }
                });
            }
            remove.setDisable(locked);
            box = new HBox(8, name, weight, ScreenKit.label("scale"), min, ScreenKit.label("to"), max, remove);
            box.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            HBox.setHgrow(name, Priority.ALWAYS);
        }

        BigDecimal number(TextField field) {
            try {
                return new BigDecimal(field.getText().trim().replace(',', '.'));
            } catch (RuntimeException e) {
                return null;
            }
        }

        CriterionRequest toRequest(int position) {
            return new CriterionRequest(name.getText() == null ? "" : name.getText().trim(), number(weight), number(min), number(max), position);
        }
    }

    @Override
    public void onShow(Object param) {
        ScreenKit.isoDates(milestoneDate);
        zoneHint.setText("Times are in " + ZONE.getId() + " (your computer's time zone).");
        ScreenKit.fit(coursesTable);
        ScreenKit.fit(editionsTable);
        ScreenKit.fit(milestonesTable);
        coursesTable.getColumns().setAll(Tables.sortableColumn("Code", 100, CourseResponse::code),
                Tables.sortableColumn("Name", 260, CourseResponse::name));
        coursesTable.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now != null && now != course) {
                selectCourse(now);
            }
        });
        editionsTable.getColumns().setAll(Tables.sortableColumn("Academic year", 160, EditionResponse::academicYear),
                Tables.sortableColumn("Course", 220, EditionResponse::label));
        editionsTable.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now != null && now != edition) {
                selectEdition(now);
            }
        });
        milestonesTable.getColumns().setAll(Tables.sortableColumn("Order", 60, m -> String.valueOf(m.position())),
                Tables.sortableColumn("Name", 220, MilestoneResponse::name),
                Tables.sortableDateTimeColumn("Deadline", 170, MilestoneResponse::deadline),
                Tables.sortableColumn("Type", 120, m -> m.type().label()));
        milestonesTable.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> fillMilestone(now));
        milestoneType.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(MilestoneType type) {
                return type == null ? "" : type.label();
            }

            @Override
            public MilestoneType fromString(String text) {
                return null;
            }
        });
        milestoneType.setItems(FXCollections.observableArrayList(MilestoneType.values()));
        milestoneType.setValue(MilestoneType.INTERMEDIATE);
        ScreenKit.placeholder(coursesTable, "No course yet", "Add the first course below, then create its editions.");
        ScreenKit.placeholder(editionsTable, "No edition yet", "Add an edition for an academic year, for example 2026/2027.");
        ScreenKit.placeholder(milestonesTable, "No milestone yet", "Add the deadlines students deliver against. One of them can be the final submission.");
        editionDeleteButton.setDisable(true);
        editionSaveButton.setDisable(true);
        milestoneDeleteButton.setDisable(true);
        if (courseForm == null) {
            courseForm = new FormGuard(() -> FormGuard.join(courseCode.getText(), courseName.getText()), this::onSaveCourse,
                    this::resetCourseForm, this::window);
            courseForm.install(courseCode, courseName);
            editionForm = new FormGuard(() -> FormGuard.join(yearField.getText()), this::onSaveEdition, this::resetEditionForm, this::window);
            editionForm.install(yearField);
            milestoneForm = new FormGuard(() -> FormGuard.join(milestoneName.getText(), milestoneDate.getValue(), milestoneTime.getText(),
                    milestoneType.getValue(), milestoneDescription.getText()), this::onSaveMilestone, this::resetMilestoneForm, this::window);
            milestoneForm.install(milestoneName, milestoneDate, milestoneTime, milestoneType, milestoneDescription);
        }
        loadCourses(null);
    }

    // ---- courses ----

    private void loadCourses(Long keep) {
        load(coursesTable, () -> app.services().editionAdmin().courses(), list -> {
            courses = list;
            ScreenKit.fill(coursesTable, list);
            Long target = keep != null ? keep : list.isEmpty() ? null : list.get(0).id();
            if (target != null) {
                list.stream().filter(c -> c.id().equals(target)).findFirst().ifPresent(c -> coursesTable.getSelectionModel().select(c));
            }
        }, () -> loadCourses(keep));
    }

    private void selectCourse(CourseResponse selected) {
        course = selected;
        courseCode.setText(selected.code());
        courseName.setText(selected.name());
        courseSaveButton.setText("Save course");
        editionSaveButton.setDisable(false);
        editionsTitle.setText("Editions of " + selected.code());
        ScreenKit.fieldError(courseCodeError, "");
        ScreenKit.fieldError(courseNameError, "");
        courseForm.markClean();
        edition = null;
        ScreenKit.setShown(editionCard, false);
        loadEditions(null);
    }

    @FXML
    private void onNewCourse() {
        if (!courseForm.discardOk()) {
            return;
        }
        course = null;
        coursesTable.getSelectionModel().clearSelection();
        resetCourseForm();
        courseForm.markClean();
        editionSaveButton.setDisable(true);
    }

    /** Escape: back to the saved course, or a blank form when a new one was being typed. */
    private void resetCourseForm() {
        courseCode.setText(course == null ? "" : course.code());
        courseName.setText(course == null ? "" : course.name());
        courseSaveButton.setText(course == null ? "Add course" : "Save course");
        ScreenKit.fieldError(courseCodeError, "");
        ScreenKit.fieldError(courseNameError, "");
    }

    @FXML
    private void onSaveCourse() {
        if (isBusy()) {
            return;
        }
        String code = courseCode.getText() == null ? "" : courseCode.getText().trim();
        String name = courseName.getText() == null ? "" : courseName.getText().trim();
        Long editingId = course == null ? null : course.id();
        List<String> others = courses.stream().filter(c -> !c.id().equals(editingId)).map(CourseResponse::code).toList();
        Map<String, String> errors = AdminValidation.validateCourse(code, name, others);
        ScreenKit.fieldError(courseCodeError, errors.get("code"));
        ScreenKit.fieldError(courseNameError, errors.get("name"));
        if (!errors.isEmpty()) {
            return;
        }
        CourseRequest request = new CourseRequest(code, name);
        run(() -> editingId == null ? app.services().editionAdmin().createCourse(request)
                : app.services().editionAdmin().updateCourse(editingId, request), saved -> {
            showSuccess(editingId == null ? "Course " + saved.code() + " added." : "Course " + saved.code() + " saved.");
            courseForm.markClean();
            loadCourses(saved.id());
        });
    }

    // ---- editions ----

    private void loadEditions(Long keep) {
        Long courseId = course.id();
        load(editionsTable, () -> app.services().editionAdmin().editions(courseId), list -> {
            editions = list;
            ScreenKit.fill(editionsTable, list);
            Long target = keep != null ? keep : list.isEmpty() ? null : list.get(0).id();
            if (target != null) {
                list.stream().filter(e -> e.id().equals(target)).findFirst().ifPresent(e -> editionsTable.getSelectionModel().select(e));
            } else {
                newEdition();
            }
        }, () -> loadEditions(keep));
    }

    private void selectEdition(EditionResponse selected) {
        edition = selected;
        yearField.setText(selected.academicYear());
        ScreenKit.fieldError(yearError, "");
        editionForm.markClean();
        editionSaveButton.setText("Save year");
        editionDeleteButton.setDisable(false);
        ScreenKit.setShown(editionCard, true);
        editionCardTitle.setText("Edition " + selected.label() + " - milestones and grading criteria");
        loadMilestones();
        loadCriteria();
    }

    @FXML
    private void onNewEdition() {
        if (editionForm.discardOk()) {
            newEdition();
        }
    }

    private void newEdition() {
        edition = null;
        editionsTable.getSelectionModel().clearSelection();
        yearField.clear();
        editionForm.markClean();
        editionSaveButton.setText("Add edition");
        editionDeleteButton.setDisable(true);
        editionSaveButton.setDisable(course == null);
        ScreenKit.fieldError(yearError, "");
        ScreenKit.setShown(editionCard, false);
    }

    /** Escape: back to the saved year, or a blank form when a new edition was being typed. */
    private void resetEditionForm() {
        yearField.setText(edition == null ? "" : edition.academicYear());
        ScreenKit.fieldError(yearError, "");
    }

    @FXML
    private void onSaveEdition() {
        if (isBusy() || course == null) {
            ScreenKit.fieldError(yearError, course == null ? "Choose a course first." : "");
            return;
        }
        String year = yearField.getText() == null ? "" : yearField.getText().trim();
        Long editingId = edition == null ? null : edition.id();
        List<String> others = editions.stream().filter(e -> !e.id().equals(editingId)).map(EditionResponse::academicYear).toList();
        Map<String, String> errors = AdminValidation.validateEdition(year, others);
        ScreenKit.fieldError(yearError, errors.get("academicYear"));
        if (!errors.isEmpty()) {
            return;
        }
        Long courseId = course.id();
        EditionRequest request = new EditionRequest(year);
        run(() -> editingId == null ? app.services().editionAdmin().createEdition(courseId, request)
                : app.services().editionAdmin().updateEdition(editingId, request), saved -> {
            showSuccess(editingId == null ? "Edition " + saved.label() + " added." : "Edition saved.");
            editionForm.markClean();
            edition = null;
            loadEditions(saved.id());
        });
    }

    @FXML
    private void onDeleteEdition() {
        EditionResponse target = edition;
        if (isBusy() || target == null || !Dialogs.confirm(window(), "Delete " + target.label() + "?",
                "The edition with its milestones and criteria is deleted for good. This only works while nobody is enrolled and there are no projects.",
                "Delete edition")) {
            return;
        }
        run(() -> {
            app.services().editionAdmin().deleteEdition(target.id());
            return target;
        }, done -> {
            showSuccess("Edition " + done.label() + " deleted.");
            ScreenKit.setShown(editionCard, false);
            edition = null;
            loadEditions(null);
        }, error -> {
            if (error.hasCode("EDITION_NOT_EMPTY")) {
                Dialogs.info(window(), "This edition cannot be deleted",
                        "It still has enrolled students, projects (rejected ones count too) or milestones with submitted files. "
                                + "Remove the enrolments first, or keep the edition: its data stays comparable with the others.");
            }
            showError(error);
        });
    }

    // ---- milestones ----

    private void loadMilestones() {
        Long id = edition.id();
        load(milestonesTable, () -> app.services().milestones().list(id), list -> {
            milestones = list;
            ScreenKit.fill(milestonesTable, list);
            newMilestone();
        }, this::loadMilestones);
    }

    private void fillMilestone(MilestoneResponse m) {
        if (m == null) {
            return;
        }
        milestoneName.setText(m.name());
        milestoneDescription.setText(m.description() == null ? "" : m.description());
        milestoneDate.setValue(m.deadline().atZone(ZONE).toLocalDate());
        milestoneTime.setText(TIME.format(m.deadline().atZone(ZONE)));
        milestoneType.setValue(m.type());
        milestoneSaveButton.setText("Save milestone");
        milestoneDeleteButton.setDisable(false);
        clearMilestoneErrors();
        milestoneForm.markClean();
    }

    @FXML
    private void onNewMilestone() {
        if (milestoneForm.discardOk()) {
            newMilestone();
        }
    }

    private void newMilestone() {
        milestonesTable.getSelectionModel().clearSelection();
        blankMilestoneForm();
        milestoneSaveButton.setText("Add milestone");
        milestoneDeleteButton.setDisable(true);
        milestoneForm.markClean();
    }

    private void blankMilestoneForm() {
        milestoneName.clear();
        milestoneDescription.clear();
        milestoneDate.setValue(null);
        milestoneTime.setText("23:59");
        milestoneType.setValue(MilestoneType.INTERMEDIATE);
        clearMilestoneErrors();
    }

    private void clearMilestoneErrors() {
        for (Label l : List.of(milestoneNameError, milestoneDeadlineError, milestoneTypeError)) {
            ScreenKit.fieldError(l, "");
        }
    }

    /** Escape: back to the saved milestone, or a blank form when a new one was being typed. */
    private void resetMilestoneForm() {
        MilestoneResponse selected = milestonesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            blankMilestoneForm();
        } else {
            fillMilestone(selected);
        }
    }

    @FXML
    private void onSaveMilestone() {
        if (isBusy() || edition == null) {
            return;
        }
        MilestoneResponse editing = milestonesTable.getSelectionModel().getSelectedItem();
        String date = milestoneDate.getValue() == null ? "" : milestoneDate.getValue().toString();
        java.time.Instant deadline = DefenceValidation.toInstant(date, milestoneTime.getText() == null ? "" : milestoneTime.getText().trim(), ZONE);
        List<MilestoneResponse> others = milestones.stream().filter(m -> editing == null || !m.id().equals(editing.id())).toList();
        Map<String, String> errors = AdminValidation.validateMilestone(milestoneName.getText(), milestoneDescription.getText(),
                deadline, milestoneType.getValue(), others);
        ScreenKit.fieldError(milestoneNameError, errors.get("name"));
        ScreenKit.fieldError(milestoneDeadlineError, errors.get("deadline"));
        ScreenKit.fieldError(milestoneTypeError, errors.get("type"));
        if (!errors.isEmpty()) {
            return;
        }
        Long editionId = edition.id();
        String description = milestoneDescription.getText() == null || milestoneDescription.getText().isBlank() ? null
                : milestoneDescription.getText().trim();
        MilestoneRequest request = new MilestoneRequest(milestoneName.getText().trim(), description, deadline,
                editing == null ? null : editing.position(), milestoneType.getValue());
        run(() -> editing == null ? app.services().milestones().create(editionId, request)
                : app.services().milestones().update(editionId, editing.id(), request), saved -> {
            showSuccess("Milestone " + saved.name() + " saved.");
            loadMilestones();
        });
    }

    @FXML
    private void onDeleteMilestone() {
        MilestoneResponse target = milestonesTable.getSelectionModel().getSelectedItem();
        if (isBusy() || target == null || edition == null || !Dialogs.confirm(window(), "Delete " + target.name() + "?",
                "The milestone is removed from the edition.", "Delete milestone")) {
            return;
        }
        Long editionId = edition.id();
        run(() -> {
            app.services().milestones().delete(editionId, target.id());
            return target;
        }, done -> {
            showSuccess("Milestone " + done.name() + " deleted.");
            loadMilestones();
        });
    }

    // ---- criteria ----

    private void loadCriteria() {
        Long id = edition.id();
        run(() -> app.services().criteria().get(id), this::showCriteria);
    }

    private void showCriteria(CriteriaResponse response) {
        locked = response.locked();
        rows.clear();
        int i = 0;
        for (CriterionResponse c : response.criteria()) {
            rows.add(new CriterionRow(i++, c.name(), ScreenKit.plain(c.weight()), ScreenKit.plain(c.scaleMin()), ScreenKit.plain(c.scaleMax())));
        }
        ScreenKit.setShown(lockedNotice, locked);
        addCriterionButton.setDisable(locked);
        saveCriteriaButton.setDisable(locked);
        rebuildRows();
    }

    private void rebuildRows() {
        criteriaRows.getChildren().clear();
        if (rows.isEmpty()) {
            criteriaRows.getChildren().add(ScreenKit.emptyState("No criteria yet",
                    "Add the criteria the jury scores, for example Report, Code and Presentation."));
        }
        for (int i = 0; i < rows.size(); i++) {
            CriterionRow row = rows.get(i);
            row.name.setId("crit-name-" + i);
            row.weight.setId("crit-weight-" + i);
            row.min.setId("crit-min-" + i);
            row.max.setId("crit-max-" + i);
            row.remove.setId("crit-remove-" + i);
            criteriaRows.getChildren().add(row.box);
        }
        updateTotal();
    }

    private List<CriterionRequest> requests() {
        List<CriterionRequest> list = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            list.add(rows.get(i).toRequest(i + 1));
        }
        return list;
    }

    private void updateTotal() {
        BigDecimal total = AdminValidation.totalWeight(requests());
        boolean ok = total.compareTo(AdminValidation.WEIGHT_TOTAL) == 0;
        totalLabel.setText("Total weight: " + ScreenKit.plain(total) + " / 100" + (ok ? "  (complete)" : ""));
        totalLabel.getStyleClass().removeAll("total-ok", "field-error");
        totalLabel.getStyleClass().add(ok ? "total-ok" : "field-error");
    }

    @FXML
    private void onAddCriterion() {
        if (locked) {
            return;
        }
        rows.add(new CriterionRow(rows.size(), "", "", "0", "20"));
        rebuildRows();
    }

    @FXML
    private void onSaveCriteria() {
        if (isBusy() || locked || edition == null) {
            return;
        }
        List<CriterionRequest> request = requests();
        Map<String, String> errors = AdminValidation.validateCriteria(request);
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).name.getStyleClass().remove("invalid");
            rows.get(i).weight.getStyleClass().remove("invalid");
            rows.get(i).min.getStyleClass().remove("invalid");
            rows.get(i).max.getStyleClass().remove("invalid");
            if (errors.containsKey("name-" + i)) {
                rows.get(i).name.getStyleClass().add("invalid");
            }
            if (errors.containsKey("weight-" + i)) {
                rows.get(i).weight.getStyleClass().add("invalid");
            }
            if (errors.containsKey("scale-" + i)) {
                rows.get(i).min.getStyleClass().add("invalid");
                rows.get(i).max.getStyleClass().add("invalid");
            }
        }
        String message = errors.containsKey("criteria") ? errors.get("criteria")
                : errors.isEmpty() ? "" : "Check the highlighted fields: a name, a weight above 0 and a scale whose maximum is above its minimum.";
        ScreenKit.fieldError(criteriaError, message);
        if (!errors.isEmpty()) {
            return;
        }
        Long id = edition.id();
        run(() -> app.services().criteria().replaceAll(id, new CriteriaReplaceRequest(request)), saved -> {
            showSuccess("Criteria saved. The weights add up to 100.");
            showCriteria(saved);
        }, (ApiException error) -> {
            showError(error);
            if (error.hasCode("CRITERIA_LOCKED")) {
                loadCriteria();
            }
        });
    }
}
