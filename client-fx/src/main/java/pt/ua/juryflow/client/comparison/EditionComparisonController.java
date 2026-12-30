package pt.ua.juryflow.client.comparison;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.common.model.EditionResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.comparison.model.EditionComparisonResponse;

/** The editions of one course side by side, with a table and two bar charts. */
public class EditionComparisonController extends BaseController {

    /** A course picked from the editions of the caller. */
    record CourseChoice(Long id, String label) {
    }

    @FXML private ComboBox<CourseChoice> coursePicker;
    @FXML private VBox emptyBox;
    @FXML private VBox resultBox;
    @FXML private TableView<String[]> metrics;
    @FXML private BarChart<String, Number> gradeChart;
    @FXML private BarChart<String, Number> stateChart;

    @Override
    public void onShow(Object param) {
        ScreenKit.fit(metrics);
        ScreenKit.placeholder(metrics, "Nothing to compare", "This course has no editions yet.");
        coursePicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(CourseChoice choice) {
                return choice == null ? "" : choice.label();
            }

            @Override
            public CourseChoice fromString(String text) {
                return null;
            }
        });
        coursePicker.valueProperty().addListener((obs, old, now) -> {
            if (now != null) {
                compare(now);
            }
        });
        loadCourses();
    }

    private void loadCourses() {
        run(() -> app.services().editions().mine(), editions -> {
            Map<Long, CourseChoice> courses = new LinkedHashMap<>();
            for (EditionResponse edition : editions) {
                courses.putIfAbsent(edition.courseId(), new CourseChoice(edition.courseId(),
                        edition.courseCode() + " - " + edition.courseName()));
            }
            coursePicker.setItems(FXCollections.observableArrayList(courses.values()));
            if (courses.isEmpty()) {
                empty("No course to compare", "There are no editions yet. Once an administrator creates editions of a course, you can compare them here.");
            } else {
                emptyBox.getChildren().clear();
                ScreenKit.setShown(emptyBox, false);
                coursePicker.getSelectionModel().selectFirst();
            }
        }, error -> {
            ScreenKit.setShown(resultBox, false);
            showError(error, this::loadCourses);
        });
    }

    private void empty(String title, String body) {
        ScreenKit.setShown(resultBox, false);
        emptyBox.getChildren().setAll(ScreenKit.emptyState(title, body));
        ScreenKit.setShown(emptyBox, true);
    }

    private void compare(CourseChoice course) {
        run(() -> app.services().comparison().compare(course.id()), this::render, error -> {
            ScreenKit.setShown(resultBox, false);
            showError(error, () -> compare(course));
        });
    }

    private void render(List<EditionComparisonResponse> editions) {
        if (editions.isEmpty()) {
            empty("No edition to compare", "This course has no editions yet.");
            return;
        }
        ScreenKit.setShown(emptyBox, false);
        ScreenKit.setShown(resultBox, true);

        metrics.getColumns().clear();
        TableColumn<String[], String> name = Tables.sortableColumn("Measure", 240, row -> row[0]);
        metrics.getColumns().add(name);
        for (int i = 0; i < editions.size(); i++) {
            int index = i + 1;
            metrics.getColumns().add(Tables.sortableColumn(editions.get(i).academicYear(), 150, row -> row[index]));
        }
        List<String[]> rows = new ArrayList<>();
        rows.add(row("Students", editions, e -> String.valueOf(e.students())));
        rows.add(row("Projects", editions, e -> String.valueOf(e.projects().total())));
        rows.add(row("Approval rate", editions, e -> Formats.percent(e.approvalRate())));
        rows.add(row("Days to approval (average)", editions, e -> e.averageDaysToApproval() == null ? Formats.EMPTY
                : String.format(java.util.Locale.UK, "%.1f", e.averageDaysToApproval())));
        rows.add(row("Final grade (average, 0 to 20)", editions, e -> Formats.grade(e.averageFinalGrade())));
        ScreenKit.fill(metrics, rows);

        gradeChart.getData().clear();
        for (EditionComparisonResponse e : editions) {
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName(e.academicYear());
            e.gradeDistribution().forEach(b -> series.getData().add(new XYChart.Data<>(b.label(), b.count())));
            gradeChart.getData().add(series);
        }
        stateChart.getData().clear();
        List<String> states = new ArrayList<>();
        for (WorkflowState state : WorkflowState.values()) {
            if (editions.stream().anyMatch(e -> e.projects().byState().getOrDefault(state.name(), 0L) > 0)) {
                states.add(state.name());
            }
        }
        for (EditionComparisonResponse e : editions) {
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName(e.academicYear());
            states.forEach(s -> series.getData().add(new XYChart.Data<>(label(s), e.projects().byState().getOrDefault(s, 0L))));
            stateChart.getData().add(series);
        }
        integerAxis(gradeChart);
        integerAxis(stateChart);
    }

    /** Whole-number ticks only: fixed bounds from the largest count, a step of 1 or more, no minor ticks. */
    private static void integerAxis(BarChart<String, Number> chart) {
        long max = 0;
        for (XYChart.Series<String, Number> series : chart.getData()) {
            for (XYChart.Data<String, Number> point : series.getData()) {
                max = Math.max(max, point.getYValue().longValue());
            }
        }
        javafx.scene.chart.NumberAxis axis = (javafx.scene.chart.NumberAxis) chart.getYAxis();
        long step = Math.max(1, (long) Math.ceil(max / 8.0));
        long upper = Math.max(step, ((max + step - 1) / step) * step);
        axis.setAutoRanging(false);
        axis.setLowerBound(0);
        axis.setUpperBound(upper);
        axis.setTickUnit(step);
        axis.setMinorTickCount(0);
        axis.setMinorTickVisible(false);
        axis.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number value) {
                return String.valueOf(value.longValue());
            }

            @Override
            public Number fromString(String text) {
                return Long.parseLong(text);
            }
        });
    }

    private static String label(String state) {
        String text = state.replace('_', ' ').toLowerCase();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String[] row(String title, List<EditionComparisonResponse> editions,
                                java.util.function.Function<EditionComparisonResponse, String> value) {
        String[] row = new String[editions.size() + 1];
        row[0] = title;
        for (int i = 0; i < editions.size(); i++) {
            row[i + 1] = value.apply(editions.get(i));
        }
        return row;
    }
}
