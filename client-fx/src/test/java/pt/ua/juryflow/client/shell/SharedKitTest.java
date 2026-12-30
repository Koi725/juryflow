package pt.ua.juryflow.client.shell;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.api.DownloadedFile;
import pt.ua.juryflow.client.common.api.Json;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.FileSaver;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.MessageKind;
import pt.ua.juryflow.client.common.ui.Navigator;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenFrame;
import pt.ua.juryflow.client.common.ui.Tables;

/** The shared helpers: dates, table sorting and empty states, dialog texts, save confirmation, Retry, the admin home. */
@ExtendWith(ApplicationExtension.class)
class SharedKitTest {

    record Row(String name, Instant when, String grade) {
    }

    private final Pane root = new Pane();

    @Start
    void start(Stage stage) {
        stage.setScene(new javafx.scene.Scene(root, 300, 200));
        stage.show();
    }

    @Test
    void datesReadLikeDayMonthYearAndTimeInLocalTime() {
        Instant moment = LocalDateTime.of(2026, 12, 30, 14, 0).atZone(ZoneId.systemDefault()).toInstant();
        assertThat(Formats.dateTime(moment)).isEqualTo("30 Dec 2026, 14:00");
        assertThat(Formats.dateTime(Instant.parse("2026-12-30T14:00:00Z"), ZoneId.of("UTC"))).isEqualTo("30 Dec 2026, 14:00");
        assertThat(Formats.dateTime(Instant.parse("2026-12-30T14:00:00Z"), ZoneId.of("Asia/Tokyo"))).isEqualTo("30 Dec 2026, 23:00");
        assertThat(Formats.dateTime(null)).isEqualTo(Formats.EMPTY);
    }

    @Test
    void tableColumnsSortByTextNumberAndDate(FxRobot robot) {
        TableView<Row> table = new TableView<>();
        TableColumn<Row, String> name = Tables.sortableColumn("Name", 100, Row::name);
        TableColumn<Row, String> grade = Tables.sortableColumn("Grade", 60, Row::grade);
        TableColumn<Row, String> when = Tables.sortableDateTimeColumn("When", 120, Row::when);
        table.getColumns().add(name);
        table.getColumns().add(grade);
        table.getColumns().add(when);
        table.setItems(FXCollections.observableArrayList(
                new Row("beta", Instant.parse("2026-12-30T14:00:00Z"), "9"),
                new Row("Alpha", null, "10"),
                new Row("gamma", Instant.parse("2026-01-02T09:00:00Z"), Formats.EMPTY)));

        robot.interact(() -> Tables.sortBy(table, name, true));
        assertThat(table.getItems()).extracting(Row::name).containsExactly("Alpha", "beta", "gamma");
        robot.interact(() -> Tables.sortBy(table, name, false));
        assertThat(table.getItems()).extracting(Row::name).containsExactly("gamma", "beta", "Alpha");
        robot.interact(() -> Tables.sortBy(table, grade, true));
        assertThat(table.getItems()).extracting(Row::name).containsExactly("beta", "Alpha", "gamma");
        robot.interact(() -> Tables.sortBy(table, when, true));
        assertThat(table.getItems()).extracting(Row::name).containsExactly("Alpha", "gamma", "beta");
    }

    @Test
    void anEmptyTableSaysWhatToDoNext(FxRobot robot) {
        TableView<Row> table = new TableView<>();
        robot.interact(() -> Tables.empty(table, "No editions yet", "Create an edition to get started."));
        assertThat(Tables.emptyText(table)).isEqualTo("No editions yet Create an edition to get started.");
        robot.interact(() -> Tables.showEmpty(table, "No results for 'x'."));
        assertThat(Tables.emptyText(table)).isEqualTo("No results for 'x'.");
    }

    @Test
    void confirmationTextsSayWhatHappens() {
        assertThat(Dialogs.UNSAVED_TEXT).contains("not saved").contains("lost");
        assertThat(Dialogs.submitText("your grades")).contains("your grades").contains("cannot be changed afterwards");
        assertThat(Dialogs.submitText(null)).isEqualTo(Dialogs.SUBMIT_TEXT).contains("cannot be changed afterwards");
    }

    @Test
    void savingAFileTellsWhereItWent(@TempDir Path dir) throws Exception {
        Path target = dir.resolve("minutes.pdf");
        DownloadedFile file = new DownloadedFile("minutes.pdf", "application/pdf", "PDF".getBytes(StandardCharsets.UTF_8));
        Path written = FileSaver.write(target, file);
        assertThat(Files.readString(written)).isEqualTo("PDF");
        assertThat(FileSaver.savedMessage(written)).isEqualTo("Saved to " + target.toAbsolutePath());
    }

    @Test
    void onlyProblemsThatMayPassAreOfferedARetry() {
        assertThat(BaseController.isRetryable(ApiException.network("down", null))).isTrue();
        assertThat(BaseController.isRetryable(new ApiException(503, "X", "m", Map.of(), null))).isTrue();
        assertThat(BaseController.isRetryable(new ApiException(400, "VALIDATION", "m", Map.of(), null))).isFalse();
        assertThat(BaseController.isRetryable(new ApiException(404, "NOT_FOUND", "m", Map.of(), null))).isFalse();
    }

    @Test
    void anErrorBannerWithRetryRunsTheWorkAgainAndCloses(FxRobot robot) {
        AtomicInteger runs = new AtomicInteger();
        ScreenFrame frame = new ScreenFrame(new Pane());
        robot.interact(() -> {
            root.getChildren().setAll(frame);
            frame.show(MessageKind.ERROR, "Cannot reach the server.", runs::incrementAndGet);
        });
        Button retry = robot.lookup("#bannerRetry").queryAs(Button.class);
        assertThat(retry.getText()).isEqualTo("Retry");
        robot.clickOn(retry);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(runs).hasValue(1);
        assertThat(robot.lookup("#bannerRetry").tryQuery()).isEmpty();
    }

    @Test
    void aBannerWithoutRetryHasNoRetryButton(FxRobot robot) {
        ScreenFrame frame = new ScreenFrame(new Pane());
        robot.interact(() -> {
            root.getChildren().setAll(frame);
            frame.show(MessageKind.ERROR, "Check the form.");
        });
        assertThat(robot.lookup("#bannerRetry").tryQuery()).isEmpty();
        assertThat(robot.lookup(".banner-text").queryAs(Label.class).getText()).isEqualTo("Check the form.");
    }

    @Test
    void administratorsHaveTheirOwnDashboardInTheAdministrationMenu() throws Exception {
        assertThat(Screen.ADMIN_DASHBOARD.fxml()).endsWith("/fxml/dashboard/admin-dashboard.fxml");
        assertThat(Screen.ADMIN_DASHBOARD.menuGroup()).isEqualTo("Administration");
        assertThat(Screen.ADMIN_DASHBOARD.helpKey()).isEqualTo("adminDashboard");
        assertThat(List.of(Screen.values()).indexOf(Screen.ADMIN_DASHBOARD))
                .isLessThan(List.of(Screen.values()).indexOf(Screen.EDITION_ADMIN));

        assertThat(Navigator.homeScreen(sessionOf("STUDENT", false))).isEqualTo(Screen.STUDENT_DASHBOARD);
        assertThat(Navigator.homeScreen(sessionOf("PROFESSOR", false))).isEqualTo(Screen.PROFESSOR_DASHBOARD);
        boolean viewExists = Navigator.class.getResource(Screen.ADMIN_DASHBOARD.fxml()) != null;
        assertThat(Navigator.homeScreen(sessionOf("PROFESSOR", true)))
                .isEqualTo(viewExists ? Screen.ADMIN_DASHBOARD : Screen.PROFESSOR_DASHBOARD);
    }

    private static Session sessionOf(String role, boolean admin) throws Exception {
        String json = "{\"id\":5,\"username\":\"u\",\"fullName\":\"U\",\"email\":\"u@x.pt\",\"role\":\"" + role
                + "\",\"admin\":" + admin + ",\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";
        Session session = new Session();
        session.start(Json.mapper().readValue(json, UserResponse.class));
        return session;
    }
}
