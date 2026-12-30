package pt.ua.juryflow.client.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.chart.BarChart;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.ScreenHarness;
import pt.ua.juryflow.client.support.StubServer;

@ExtendWith(ApplicationExtension.class)
class EditionComparisonScreenTest {

    private static final String COMPARISON = "[{\"editionId\":1,\"academicYear\":\"2025/2026\",\"students\":24,"
            + "\"projects\":{\"total\":9,\"byState\":{\"PROPOSED\":1,\"GRADED\":6,\"CLOSED\":2}},\"approvalRate\":0.8889,\"averageDaysToApproval\":3.25,\"averageFinalGrade\":14.37,"
            + "\"gradeDistribution\":[{\"label\":\"0-9.4\",\"count\":1},{\"label\":\"9.5-13.4\",\"count\":6},{\"label\":\"13.5-16.4\",\"count\":12},{\"label\":\"16.5-20\",\"count\":5}]},"
            + "{\"editionId\":2,\"academicYear\":\"2026/2027\",\"students\":30,\"projects\":{\"total\":11,\"byState\":{\"GRADED\":4,\"IN_PROGRESS\":7}},"
            + "\"approvalRate\":1.0,\"averageDaysToApproval\":null,\"averageFinalGrade\":null,"
            + "\"gradeDistribution\":[{\"label\":\"0-9.4\",\"count\":0},{\"label\":\"9.5-13.4\",\"count\":0},{\"label\":\"13.5-16.4\",\"count\":0},{\"label\":\"16.5-20\",\"count\":0}]}]";

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/editions/mine", 200, "[{\"id\":1,\"courseId\":3,\"courseCode\":\"PTDA\",\"courseName\":\"Projeto\",\"academicYear\":\"2025/2026\"},"
                    + "{\"id\":2,\"courseId\":3,\"courseCode\":\"PTDA\",\"courseName\":\"Projeto\",\"academicYear\":\"2026/2027\"}]")
            .on("GET", "/api/courses/3/editions/comparison", 200, COMPARISON);
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.EDITION_COMPARISON, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private void reopen(FxRobot robot) {
        robot.interact(() -> harness.context.navigator().go(Screen.EDITION_COMPARISON, null));
        robot.sleep(600);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    @SuppressWarnings("unchecked")
    void theMeasuresSortByAColumn(FxRobot robot) {
        robot.sleep(600);
        WaitForAsyncUtils.waitForFxEvents();
        TableView<String[]> metrics = robot.lookup("#metrics").queryAs(TableView.class);
        robot.interact(() -> pt.ua.juryflow.client.common.ui.Tables.sortBy(metrics, metrics.getColumns().get(0), true));
        assertThat(metrics.getItems().get(0)[0]).isEqualTo("Approval rate");
        robot.interact(() -> pt.ua.juryflow.client.common.ui.Tables.sortBy(metrics, metrics.getColumns().get(0), false));
        assertThat(metrics.getItems().get(0)[0]).isEqualTo("Students");
    }

    @Test
    void aCourseWithoutEditionsSaysWhatToDo(FxRobot robot) {
        stub.on("GET", "/api/editions/mine", 200, "[]");
        reopen(robot);
        assertThat(robot.lookup("No course to compare").tryQuery()).isPresent();
        assertThat(robot.lookup("#resultBox").queryAs(javafx.scene.layout.VBox.class).isVisible()).isFalse();
    }

    @Test
    void aFailedComparisonOffersRetry(FxRobot robot) {
        stub.on("GET", "/api/courses/3/editions/comparison", 500, "{\"code\":\"INTERNAL\",\"message\":\"x\"}");
        reopen(robot);
        assertThat(robot.lookup("#bannerRetry").tryQuery()).isPresent();
        stub.on("GET", "/api/courses/3/editions/comparison", 200, COMPARISON);
        robot.clickOn("#bannerRetry");
        robot.sleep(600);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#resultBox").queryAs(javafx.scene.layout.VBox.class).isVisible()).isTrue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void showsTheEditionsSideBySideWithTwoCharts(FxRobot robot) {
        robot.sleep(600);
        WaitForAsyncUtils.waitForFxEvents();
        TableView<String[]> metrics = robot.lookup("#metrics").queryAs(TableView.class);
        assertThat(metrics.getColumns()).hasSize(3);
        assertThat(metrics.getItems()).anySatisfy(row -> assertThat(row).containsExactly("Approval rate", "88.9%", "100.0%"));
        assertThat(metrics.getItems()).anySatisfy(row -> assertThat(row).containsExactly("Final grade (average, 0 to 20)", "14.37", "—"));
        assertThat(robot.lookup("#gradeChart").queryAs(BarChart.class).getData()).hasSize(2);
        BarChart<String, Number> states = robot.lookup("#stateChart").queryAs(BarChart.class);
        assertThat(states.getData().get(0).getData()).hasSize(4);
        for (String id : new String[] {"#gradeChart", "#stateChart"}) {
            javafx.scene.chart.NumberAxis axis = (javafx.scene.chart.NumberAxis) robot.lookup(id).queryAs(BarChart.class).getYAxis();
            assertThat(axis.isAutoRanging()).isFalse();
            assertThat(axis.getMinorTickCount()).isZero();
            assertThat(axis.getTickUnit()).isGreaterThanOrEqualTo(1.0).isEqualTo(Math.rint(axis.getTickUnit()));
            assertThat(axis.getUpperBound()).isEqualTo(Math.rint(axis.getUpperBound()));
        }
        // five metric rows and no blank row: the table is exactly as high as its rows
        assertThat(metrics.getPrefHeight()).isEqualTo(40 + 5 * metrics.getFixedCellSize() + 4);
        robot.interact(() -> harness.snapshot("edition-comparison"));
    }
}
