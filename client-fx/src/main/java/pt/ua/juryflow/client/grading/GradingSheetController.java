package pt.ua.juryflow.client.grading;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.defence.ProjectPicker;
import pt.ua.juryflow.client.grading.model.FinalGradeResponse;
import pt.ua.juryflow.client.grading.model.GradePreview;
import pt.ua.juryflow.client.grading.model.GradingCriterionResponse;
import pt.ua.juryflow.client.grading.model.GradingSheetResponse;
import pt.ua.juryflow.client.grading.model.ScoresRequest;

/** The jury member's matrix of students and criteria, with the live grade of each student. */
public class GradingSheetController extends BaseController {

    private record Loaded(GradingSheetResponse sheet, List<FinalGradeResponse> grades) {
    }

    @FXML private Label subtitle;
    @FXML private VBox pickerBox;
    @FXML private VBox sheetBox;
    @FXML private Label projectTitle;
    @FXML private Label stateBadge;
    @FXML private VBox notice;
    @FXML private Label noticeText;
    @FXML private GridPane matrix;
    @FXML private VBox editCard;
    @FXML private VBox readOnlyCard;
    @FXML private VBox readOnlyBox;
    @FXML private VBox formulaBox;
    @FXML private Label formulaText;
    @FXML private Label matrixError;
    @FXML private Button saveButton;
    @FXML private Button submitButton;
    @FXML private Label lockedHint;
    @FXML private VBox membersBox;
    @FXML private VBox gradesCard;
    @FXML private Label gradesTitle;
    @FXML private TableView<FinalGradeResponse> gradesTable;
    @FXML private Button minutesButton;

    private Long projectId;
    private GradingSheetResponse sheet;
    private final Map<String, TextField> fields = new LinkedHashMap<>();
    private final Map<Long, Label> gradeLabels = new HashMap<>();

    @Override
    public void onShow(Object param) {
        if (param instanceof Long id) {
            projectId = id;
            ScreenKit.setShown(pickerBox, false);
            load();
        } else {
            showPicker();
        }
    }

    private void showPicker() {
        ScreenKit.setShown(sheetBox, false);
        ScreenKit.setShown(pickerBox, true);
        run(() -> app.services().defences().jury(), defences -> ProjectPicker.fill(pickerBox,
                defences.stream().filter(d -> d.project() == null || d.project().state() == WorkflowState.DEFENDED
                        || d.project().state() == WorkflowState.GRADED).toList(),
                "Open sheet", id -> app.navigator().go(Screen.GRADING_SHEET, id),
                "No sheet to fill in",
                "A grading sheet opens once a defence you sit on has been held. Until then there is nothing to score."));
    }

    private void load() {
        run(() -> {
            GradingSheetResponse loaded = app.services().grading().sheet(projectId);
            List<FinalGradeResponse> grades = List.of();
            try {
                grades = app.services().grading().grades(projectId);
            } catch (ApiException ignored) {
                // The sheet is still useful without the grades table.
            }
            return new Loaded(loaded, grades);
        }, loaded -> {
            sheet = loaded.sheet();
            render(loaded);
        });
    }

    private GradingSheetResponse.MemberScores mine() {
        return sheet.members().stream().filter(m -> m.member().id().equals(sheet.callerId())).findFirst().orElse(null);
    }

    private boolean editable() {
        GradingSheetResponse.MemberScores own = mine();
        return own != null && !own.submitted() && sheet.projectState() == WorkflowState.DEFENDED;
    }

    private void render(Loaded loaded) {
        ScreenKit.setShown(sheetBox, true);
        projectTitle.setText(sheet.projectTitle());
        StatusBadge.apply(stateBadge, sheet.projectState());
        boolean onJury = mine() != null;
        subtitle.setText(onJury ? "Score every student on every criterion. Each criterion has its own scale; the grade is shown on the 0 to 20 scale."
                : "Follow the sheets the jury members submitted. Nothing can be changed here.");
        ScreenKit.setShown(editCard, onJury);
        ScreenKit.setShown(readOnlyCard, !onJury);
        formulaText.setText(formula(sheet));
        if (onJury) {
            buildMatrix();
        } else {
            buildReadOnly();
        }
        boolean editable = editable();
        saveButton.setDisable(!editable);
        submitButton.setDisable(!editable);
        String message = null;
        if (mine() == null) {
            message = "You are not on the jury of this defence, so you can only follow the sheets that were submitted.";
        } else if (mine().submitted()) {
            message = "You submitted your sheet. It is locked and cannot be changed.";
        } else if (sheet.projectState() != WorkflowState.DEFENDED) {
            message = "Scores can only be written once the defence session is closed.";
        }
        ScreenKit.setShown(notice, message != null);
        noticeText.setText(message == null ? "" : message);
        ScreenKit.setShown(lockedHint, false);
        renderMembers();
        renderGrades(loaded.grades());
        ScreenKit.setShown(minutesButton, sheet.projectState() == WorkflowState.DEFENDED
                || sheet.projectState() == WorkflowState.GRADED || sheet.projectState() == WorkflowState.CLOSED);
        ScreenKit.fieldError(matrixError, "");
    }

    /** Plain words on how the grade of a student comes about; it changes with every score typed. */
    static String formula(GradingSheetResponse sheet) {
        String top = ScreenKit.plain(sheet.scale().max());
        return "Each score is compared with the scale of its own criterion, so 15 out of 20 and 7.5 out of 10 count the same. "
                + "That share is multiplied by the weight of the criterion and the results are added up. "
                + "The total is shown as a grade from " + ScreenKit.plain(sheet.scale().min()) + " to " + top
                + ", rounded to two decimals. The grade next to a student updates as you type; "
                + "it stays empty until every criterion has a valid score.";
    }

    /** For a supervisor or an administrator: the submitted sheets as plain tables, nothing to edit. */
    private void buildReadOnly() {
        readOnlyBox.getChildren().clear();
        fields.clear();
        gradeLabels.clear();
        List<GradingSheetResponse.MemberScores> visible = sheet.members().stream()
                .filter(m -> m.submitted() && m.scores() != null).toList();
        if (visible.isEmpty()) {
            readOnlyBox.getChildren().add(ScreenKit.emptyState("No sheet submitted yet",
                    "The scores of a jury member appear here once they submit their sheet."));
            return;
        }
        for (GradingSheetResponse.MemberScores member : visible) {
            GridPane grid = new GridPane();
            grid.getStyleClass().add("score-grid");
            grid.add(headCell("Student", null), 0, 0);
            List<GradingCriterionResponse> criteria = sheet.criteria();
            for (int c = 0; c < criteria.size(); c++) {
                GradingCriterionResponse criterion = criteria.get(c);
                grid.add(headCell(criterion.name(), "weight " + ScreenKit.plain(criterion.weight()) + "%  ·  scale "
                        + ScreenKit.plain(criterion.scaleMin()) + " to " + ScreenKit.plain(criterion.scaleMax())), c + 1, 0);
            }
            grid.add(headCell("Grade", null), criteria.size() + 1, 0);
            int row = 1;
            for (PersonRef student : sheet.students()) {
                grid.add(ScreenKit.label(student.fullName(), "score-student"), 0, row);
                Map<Long, BigDecimal> cells = member.scores().getOrDefault(student.id(), Map.of());
                for (int c = 0; c < criteria.size(); c++) {
                    Label value = ScreenKit.label(cells.get(criteria.get(c).id()) == null ? Formats.EMPTY : ScreenKit.plain(cells.get(criteria.get(c).id())), "score-cell");
                    value.setMaxWidth(Double.MAX_VALUE);
                    grid.add(value, c + 1, row);
                }
                Label grade = ScreenKit.label(Formats.grade(GradePreview.grade(criteria, sheet.scale(), cells)), "score-grade");
                grade.setMaxWidth(Double.MAX_VALUE);
                grid.add(grade, criteria.size() + 1, row);
                row++;
            }
            for (int i = 0; i <= criteria.size() + 1; i++) {
                javafx.scene.layout.ColumnConstraints constraints = new javafx.scene.layout.ColumnConstraints();
                constraints.setHgrow(i == 0 ? Priority.ALWAYS : Priority.SOMETIMES);
                constraints.setMinWidth(i == 0 ? 160 : 120);
                grid.getColumnConstraints().add(constraints);
            }
            readOnlyBox.getChildren().addAll(ScreenKit.label(member.member().fullName(), "section-title"), grid);
        }
    }

    private void buildMatrix() {
        matrix.getChildren().clear();
        fields.clear();
        gradeLabels.clear();
        GradingSheetResponse.MemberScores own = mine();
        List<GradingCriterionResponse> criteria = sheet.criteria();
        matrix.add(headCell("Student", null), 0, 0);
        for (int c = 0; c < criteria.size(); c++) {
            GradingCriterionResponse criterion = criteria.get(c);
            matrix.add(headCell(criterion.name(), "weight " + ScreenKit.plain(criterion.weight()) + "%  ·  scale "
                    + ScreenKit.plain(criterion.scaleMin()) + " to " + ScreenKit.plain(criterion.scaleMax())), c + 1, 0);
        }
        matrix.add(headCell("Grade", "on " + ScreenKit.plain(sheet.scale().min()) + " to "
                + ScreenKit.plain(sheet.scale().max())), criteria.size() + 1, 0);
        int row = 1;
        for (PersonRef student : sheet.students()) {
            Label name = ScreenKit.label(student.fullName(), "score-student");
            name.setMaxWidth(Double.MAX_VALUE);
            matrix.add(name, 0, row);
            Map<Long, BigDecimal> saved = own == null || own.scores() == null ? Map.of()
                    : own.scores().getOrDefault(student.id(), Map.of());
            for (int c = 0; c < criteria.size(); c++) {
                GradingCriterionResponse criterion = criteria.get(c);
                TextField input = new TextField();
                input.setId("cell-" + student.id() + "-" + criterion.id());
                input.getStyleClass().add("score-input");
                input.setAccessibleText("Score of " + student.fullName() + " for " + criterion.name());
                BigDecimal value = saved.get(criterion.id());
                input.setText(value == null ? "" : ScreenKit.plain(value));
                input.setEditable(editable());
                input.setDisable(own == null);
                input.textProperty().addListener((obs, old, now) -> refresh(student.id(), criterion, input));
                fields.put(student.id() + "-" + criterion.id(), input);
                VBox cell = new VBox(input);
                cell.getStyleClass().add("score-cell");
                matrix.add(cell, c + 1, row);
            }
            Label grade = ScreenKit.label("—", "score-grade", "score-grade-empty");
            grade.setId("grade-" + student.id());
            grade.setMaxWidth(Double.MAX_VALUE);
            gradeLabels.put(student.id(), grade);
            matrix.add(grade, criteria.size() + 1, row);
            updateGrade(student.id());
            row++;
        }
        for (int i = 0; i <= criteria.size() + 1; i++) {
            javafx.scene.layout.ColumnConstraints constraints = new javafx.scene.layout.ColumnConstraints();
            constraints.setHgrow(i == 0 ? Priority.ALWAYS : Priority.SOMETIMES);
            constraints.setMinWidth(i == 0 ? 160 : 120);
            matrix.getColumnConstraints().add(constraints);
        }
    }

    private static VBox headCell(String title, String detail) {
        VBox box = new VBox(ScreenKit.label(title, "score-head-title"));
        if (detail != null) {
            box.getChildren().add(ScreenKit.label(detail, "field-hint"));
        }
        box.getStyleClass().add("score-head");
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private BigDecimal parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void refresh(Long studentId, GradingCriterionResponse criterion, TextField input) {
        String text = input.getText();
        BigDecimal value = parse(text);
        boolean unreadable = text != null && !text.isBlank() && value == null;
        String error = unreadable ? "Enter a number" : GradePreview.cellError(criterion, value);
        input.getStyleClass().remove("invalid");
        if (error != null) {
            input.getStyleClass().add("invalid");
        }
        updateGrade(studentId);
    }

    private void updateGrade(Long studentId) {
        Map<Long, BigDecimal> cells = new HashMap<>();
        for (GradingCriterionResponse criterion : sheet.criteria()) {
            TextField input = fields.get(studentId + "-" + criterion.id());
            cells.put(criterion.id(), input == null ? null : parse(input.getText()));
        }
        BigDecimal grade = GradePreview.grade(sheet.criteria(), sheet.scale(), cells);
        Label label = gradeLabels.get(studentId);
        label.setText(Formats.grade(grade));
        label.getStyleClass().remove("score-grade-empty");
        if (grade == null) {
            label.getStyleClass().add("score-grade-empty");
        }
    }

    private Map<Long, Map<Long, BigDecimal>> collect() {
        Map<Long, Map<Long, BigDecimal>> scores = new LinkedHashMap<>();
        for (PersonRef student : sheet.students()) {
            Map<Long, BigDecimal> row = new LinkedHashMap<>();
            for (GradingCriterionResponse criterion : sheet.criteria()) {
                row.put(criterion.id(), parse(fields.get(student.id() + "-" + criterion.id()).getText()));
            }
            scores.put(student.id(), row);
        }
        return scores;
    }

    /** Marks the cells the checks (or the server) refused and answers whether the sheet can go on. */
    private boolean check(boolean requireAll) {
        Map<String, String> errors = new LinkedHashMap<>(GradePreview.validate(sheet.criteria(),
                sheet.students().stream().map(PersonRef::id).toList(), collect(), requireAll));
        fields.forEach((key, input) -> {
            String text = input.getText();
            if (text != null && !text.isBlank() && parse(text) == null) {
                errors.put(key, "Enter a number");
            }
        });
        markErrors(errors);
        return errors.isEmpty();
    }

    private void markErrors(Map<String, String> errors) {
        fields.forEach((key, input) -> {
            input.getStyleClass().remove("invalid");
            if (errors.containsKey(key)) {
                input.getStyleClass().add("invalid");
            }
        });
        if (errors.isEmpty()) {
            ScreenKit.fieldError(matrixError, "");
        } else {
            ScreenKit.fieldError(matrixError, errors.size() == 1 ? errors.values().iterator().next()
                    : "Check the " + errors.size() + " highlighted cells: every score must be a number inside its scale.");
        }
    }

    @FXML
    private void onSave() {
        if (isBusy() || !check(false)) {
            return;
        }
        run(() -> app.services().grading().saveScores(projectId, new ScoresRequest(collect())), saved -> {
            showSuccess("Scores saved. You can keep editing until you submit.");
        }, this::failed);
    }

    @FXML
    private void onSubmit() {
        if (isBusy() || !check(true)) {
            return;
        }
        if (!Dialogs.confirmSubmit(window(), "your grading sheet")) {
            return;
        }
        run(() -> app.services().grading().submit(projectId, new ScoresRequest(collect())), submitted -> {
            showSuccess("Sheet submitted. Thank you.");
            load();
        }, this::failed);
    }

    private void failed(ApiException error) {
        if (!error.fieldErrors().isEmpty()) {
            markErrors(error.fieldErrors());
        }
        showError(error);
    }

    private void renderMembers() {
        membersBox.getChildren().clear();
        for (GradingSheetResponse.MemberScores member : sheet.members()) {
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            boolean you = member.member().id().equals(sheet.callerId());
            HBox row = new HBox(10, ScreenKit.label(member.member().fullName() + (you ? " (you)" : "")), spacer,
                    StatusBadge.text(member.submitted() ? "Submitted" : "Not submitted",
                            member.submitted() ? "success" : "neutral"));
            row.setAlignment(Pos.CENTER_LEFT);
            membersBox.getChildren().add(row);
        }
    }

    private void renderGrades(List<FinalGradeResponse> grades) {
        boolean final_ = sheet.projectState() == WorkflowState.GRADED || sheet.projectState() == WorkflowState.CLOSED;
        boolean show = !grades.isEmpty() && (final_ || sheet.members().stream().anyMatch(m -> m.submitted()));
        ScreenKit.setShown(gradesCard, show);
        gradesTitle.setText(final_ ? "Final grades" : "Grades from the submitted sheets so far");
        ScreenKit.fit(gradesTable);
        ScreenKit.placeholder(gradesTable, "No grades yet", "Grades appear once a jury member has submitted a sheet.");
        gradesTable.getColumns().clear();
        gradesTable.getColumns().add(Tables.sortableColumn("Student", 240, g -> g.student().fullName()));
        for (int i = 0; i < sheet.members().size(); i++) {
            int index = i;
            gradesTable.getColumns().add(Tables.sortableColumn(sheet.members().get(i).member().fullName(), 150,
                    g -> index < g.memberGrades().size() ? Formats.grade(g.memberGrades().get(index)) : Formats.EMPTY));
        }
        gradesTable.getColumns().add(Tables.sortableColumn("Final grade", 120, g -> Formats.grade(g.finalGrade())));
        ScreenKit.fill(gradesTable, new ArrayList<>(grades));
    }

    @FXML
    private void onMinutes() {
        app.navigator().go(Screen.MINUTES, projectId);
    }
}
