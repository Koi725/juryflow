package pt.ua.juryflow.client.minutes;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.FileSaver;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.defence.ProjectPicker;
import pt.ua.juryflow.client.minutes.model.CriterionSummaryResponse;
import pt.ua.juryflow.client.minutes.model.MinutesResponse;

/** Preview of the minutes (draft or official), the PDF download and closing a graded project. */
public class MinutesController extends BaseController {

    @FXML private VBox pickerBox;
    @FXML private VBox docBox;
    @FXML private Label officialBadge;
    @FXML private Label stateBadge;
    @FXML private Button pdfButton;
    @FXML private Button closeButton;
    @FXML private VBox draftNotice;
    @FXML private VBox document;

    private Long projectId;

    @Override
    public void onShow(Object param) {
        if (param instanceof Long id) {
            projectId = id;
            load();
        } else {
            ScreenKit.setShown(pickerBox, true);
            run(() -> app.services().defences().jury(), defences -> ProjectPicker.fill(pickerBox,
                    defences.stream().filter(d -> d.project() == null || d.project().state() == WorkflowState.DEFENDED
                            || d.project().state() == WorkflowState.GRADED || d.project().state() == WorkflowState.CLOSED).toList(),
                    "Open minutes", id -> app.navigator().go(Screen.MINUTES, id),
                    "No minutes yet", "Minutes exist once a defence has taken place."));
        }
    }

    private void load() {
        run(() -> app.services().minutes().get(projectId), this::render, error -> {
            ScreenKit.setShown(docBox, false);
            showError(error);
        });
    }

    private void render(MinutesResponse m) {
        ScreenKit.setShown(docBox, true);
        StatusBadge.apply(stateBadge, m.projectState());
        officialBadge.getStyleClass().removeIf(s -> s.startsWith("badge"));
        officialBadge.getStyleClass().addAll("badge", m.official() ? "badge-success" : "badge-warning");
        officialBadge.setText(m.official() ? "Official" : "Draft");
        ScreenKit.setShown(draftNotice, !m.official());
        ScreenKit.setShown(closeButton, m.projectState() == WorkflowState.GRADED);
        document.getChildren().setAll(buildDocument(m));
    }

    private List<Node> buildDocument(MinutesResponse m) {
        List<Node> nodes = new ArrayList<>();
        nodes.add(ScreenKit.label("Defence minutes: " + m.projectTitle(), "page-title"));
        GridPane facts = new GridPane();
        facts.getStyleClass().add("form-grid");
        String[][] rows = {
                {"Course", m.course() + "  " + m.academicYear()},
                {"Defence", Formats.dateTime(m.startsAt()) + ", room " + m.room() + ", " + m.durationMin() + " min"},
                {"Supervisor", m.supervisor() == null ? Formats.EMPTY : m.supervisor().fullName()},
                {"Jury", names(m.jury())}};
        for (int i = 0; i < rows.length; i++) {
            facts.add(ScreenKit.label(rows[i][0], "field-label"), 0, i);
            facts.add(ScreenKit.wrapped(rows[i][1]), 1, i);
        }
        nodes.add(facts);

        nodes.add(ScreenKit.label("Students", "section-title"));
        TableView<MinutesResponse.StudentLine> students = table(m.students().size());
        students.getColumns().add(ScreenKit.column("Name", 320, MinutesResponse.StudentLine::fullName));
        students.getColumns().add(ScreenKit.column("Student number", 160, MinutesResponse.StudentLine::studentNumber));
        students.setItems(FXCollections.observableArrayList(m.students()));
        nodes.add(students);

        nodes.add(ScreenKit.label("Attendance", "section-title"));
        nodes.add(m.attendance().isEmpty() ? ScreenKit.label("Not recorded.", "muted") : attendance(m));

        nodes.add(ScreenKit.label("Time used", "section-title"));
        if (m.times().isEmpty()) {
            nodes.add(ScreenKit.label("Not recorded.", "muted"));
        } else {
            TableView<pt.ua.juryflow.client.defence.model.SessionResponse.Time> times = table(m.times().size());
            times.getColumns().add(ScreenKit.column("Party", 280, t -> t.party()));
            times.getColumns().add(ScreenKit.column("Planned (min)", 140, t -> String.valueOf(t.plannedMin())));
            times.getColumns().add(ScreenKit.column("Used (min)", 140, t -> String.valueOf(t.usedMin())));
            times.setItems(FXCollections.observableArrayList(m.times()));
            nodes.add(times);
        }

        nodes.add(ScreenKit.label("Behaviour notes", "section-title"));
        if (m.behaviour().isEmpty()) {
            nodes.add(ScreenKit.label("No notes.", "muted"));
        }
        m.behaviour().forEach(b -> nodes.add(ScreenKit.wrapped(b.student().fullName() + ": " + Formats.orDash(b.note()))));

        nodes.add(ScreenKit.label("Scores per criterion (average of the jury)", "section-title"));
        if (m.criteria().isEmpty()) {
            nodes.add(ScreenKit.label("No sheet has been submitted yet.", "muted"));
        } else {
            nodes.add(criteria(m));
        }

        nodes.add(ScreenKit.label(m.official() ? "Final grades" : "Grades so far", "section-title"));
        TableView<pt.ua.juryflow.client.grading.model.FinalGradeResponse> finals = table(m.finals().size());
        finals.setId("finalsTable");
        finals.getColumns().add(ScreenKit.column("Student", 320, f -> f.student().fullName()));
        finals.getColumns().add(ScreenKit.column("Final grade (0 to " + ScreenKit.plain(m.scaleMax()) + ")", 220,
                f -> Formats.grade(f.finalGrade())));
        finals.setItems(FXCollections.observableArrayList(m.finals()));
        nodes.add(m.finals().isEmpty() ? ScreenKit.label("No grades yet.", "muted") : finals);
        return nodes;
    }

    private Node attendance(MinutesResponse m) {
        VBox box = new VBox(4);
        m.attendance().forEach(a -> box.getChildren().add(ScreenKit.label(a.person().fullName() + "  ("
                + a.role().name().toLowerCase() + ")  " + (a.present() ? "present" : "absent"))));
        return box;
    }

    private Node criteria(MinutesResponse m) {
        TableView<PersonRef> table = table(m.students().size());
        table.getColumns().add(ScreenKit.column("Student", 240, PersonRef::fullName));
        for (CriterionSummaryResponse c : m.criteria()) {
            table.getColumns().add(ScreenKit.column(c.name() + " (" + ScreenKit.plain(c.weight()) + "%)", 170, student ->
                    c.averages().stream().filter(a -> a.student().id().equals(student.id())).findFirst()
                            .map(a -> Formats.grade(a.average())).orElse(Formats.EMPTY)));
        }
        table.setItems(FXCollections.observableArrayList(m.students().stream()
                .map(s -> new PersonRef(s.id(), s.fullName())).toList()));
        return table;
    }

    private static String names(List<PersonRef> people) {
        return people.isEmpty() ? Formats.EMPTY : people.stream().map(PersonRef::fullName).collect(Collectors.joining(", "));
    }

    private static <T> TableView<T> table(int rows) {
        TableView<T> table = new TableView<>();
        table.setFixedCellSize(38);
        table.setPrefHeight(46 + 38.0 * Math.max(1, rows));
        table.setMinHeight(table.getPrefHeight());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        return table;
    }

    @FXML
    private void onPdf() {
        if (isBusy()) {
            return;
        }
        run(() -> app.services().minutes().pdf(projectId), file ->
                FileSaver.save(window(), file).ifPresent(path -> showSuccess("Saved " + path.getFileName())));
    }

    @FXML
    private void onClose() {
        if (isBusy() || !Dialogs.confirm(window(), "Close the project?",
                "Closing makes the grades final and lets the students read their own grade. This cannot be undone.",
                "Close project")) {
            return;
        }
        run(() -> app.services().minutes().close(projectId), closed -> {
            showSuccess("Project closed. The minutes are official.");
            render(closed);
        });
    }
}
