package pt.ua.juryflow.client.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import javafx.scene.input.KeyCode;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.support.ScreenHarness;
import pt.ua.juryflow.client.support.StubServer;

@ExtendWith(ApplicationExtension.class)
class StudentsAdminScreenTest {

    private static final String STUDENT = "{\"id\":9,\"username\":\"ana\",\"fullName\":\"Ana Costa\",\"email\":\"ana@ua.pt\",\"role\":\"STUDENT\","
            + "\"admin\":false,\"active\":true,\"studentNumber\":\"100001\",\"mustChangePassword\":false}";
    private static final String BAD = "{\"dryRun\":true,\"committed\":false,\"totalRows\":2,\"created\":1,\"skippedExisting\":0,\"errors\":1,\"rows\":["
            + "{\"rowNumber\":2,\"studentNumber\":\"1\",\"username\":\"a\",\"status\":\"CREATED\",\"message\":\"ok\",\"initialPassword\":null},"
            + "{\"rowNumber\":3,\"studentNumber\":\"2\",\"username\":\"b\",\"status\":\"ERROR\",\"message\":\"Invalid email\",\"initialPassword\":null}]}";
    private static final String GOOD = "{\"dryRun\":true,\"committed\":false,\"totalRows\":2,\"created\":2,\"skippedExisting\":0,\"errors\":0,\"rows\":["
            + "{\"rowNumber\":2,\"studentNumber\":\"1\",\"username\":\"a\",\"status\":\"CREATED\",\"message\":\"ok\",\"initialPassword\":null},"
            + "{\"rowNumber\":3,\"studentNumber\":\"2\",\"username\":\"b\",\"status\":\"CREATED\",\"message\":\"ok\",\"initialPassword\":null}]}";
    private static final String COMMITTED = GOOD.replace("\"dryRun\":true,\"committed\":false", "\"dryRun\":false,\"committed\":true")
            .replace("\"username\":\"a\"", "\"username\":\"a\"").replaceFirst("\"initialPassword\":null", "\"initialPassword\":\"Xk29-first\"")
            .replaceFirst("\"initialPassword\":null", "\"initialPassword\":\"Pq81-second\"");

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/editions/mine", 200, "[{\"id\":7,\"courseId\":3,\"courseCode\":\"PTDA\",\"courseName\":\"Projeto\",\"academicYear\":\"2026/2027\"}]")
            .on("GET", "/api/editions/7/students", 200, "[]")
            .on("GET", "/api/users", 200, "{\"items\":[" + STUDENT + "],\"page\":0,\"size\":15,\"totalElements\":1,\"totalPages\":1}");
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.STUDENTS_ADMIN, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private void settle(FxRobot robot) {
        robot.sleep(400);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private Path workbook(Path dir) throws IOException {
        return Files.write(dir.resolve("class.xlsx"), new byte[] {1, 2, 3});
    }

    @Test
    void dryRunWithErrorsBlocksTheRealImport(FxRobot robot, @TempDir Path dir) throws IOException {
        stub.on("POST", "/api/editions/7/students/import", 200, BAD);
        settle(robot);
        robot.clickOn("#importPath").write(workbook(dir).toString());
        robot.clickOn("#dryRunButton");
        settle(robot);
        assertThat(stub.lastRequest().query()).isEqualTo("dryRun=true");
        assertThat(robot.lookup("#reportSummary").queryAs(Label.class).getText()).contains("1 with errors");
        assertThat(robot.lookup("#reportTable").queryAs(TableView.class).getItems()).hasSize(2);
        assertThat(robot.lookup("#commitButton").queryAs(Button.class).isDisabled()).isTrue();
        robot.interact(() -> harness.snapshot("students-import-errors"));
    }

    @Test
    void cleanDryRunThenCommitShowsOneTimePasswords(FxRobot robot, @TempDir Path dir) throws IOException {
        stub.on("POST", "/api/editions/7/students/import", 200, GOOD);
        settle(robot);
        robot.clickOn("#importPath").write(workbook(dir).toString());
        robot.clickOn("#dryRunButton");
        settle(robot);
        assertThat(robot.lookup("#commitButton").queryAs(Button.class).isDisabled()).isFalse();
        stub.on("POST", "/api/editions/7/students/import", 200, COMMITTED);
        robot.clickOn("#commitButton");
        settle(robot);
        robot.type(javafx.scene.input.KeyCode.ENTER);   // confirm in the dialog
        settle(robot);
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST")).map(StubServer.Recorded::query))
                .containsExactly("dryRun=true", "dryRun=false");
        assertThat(robot.lookup("Xk29-first").tryQuery()).isPresent();
        assertThat(robot.lookup("#copyAllButton").tryQuery()).isPresent();
        assertThat(robot.lookup("#commitButton").queryAs(Button.class).isDisabled()).isTrue();
        robot.interact(() -> harness.snapshot("students-import-done"));
    }

    @Test
    void registrationIsValidatedFirst(FxRobot robot) {
        settle(robot);
        robot.interact(() -> robot.lookup("#registerButton").queryAs(Button.class).fire());
        assertThat(robot.lookup("#studentNumberError").queryAs(Label.class).getText()).isEqualTo("Up to 32 letters or digits");
        assertThat(robot.lookup("#passwordError").queryAs(Label.class).getText()).isEqualTo("8 to 72 characters");
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST"))).isEmpty();
        robot.interact(() -> harness.snapshot("students-admin"));
    }

    private static final String ALL_STUDENTS = "{\"items\":[" + STUDENT + "," + STUDENT.replace("\"id\":9", "\"id\":10").replace("ana", "rui")
            + "],\"page\":0,\"size\":15,\"totalElements\":2,\"totalPages\":1}";
    private static final String ONE_STUDENT = "{\"items\":[" + STUDENT + "],\"page\":0,\"size\":15,\"totalElements\":1,\"totalPages\":1}";
    private static final String NO_STUDENTS = "{\"items\":[],\"page\":0,\"size\":15,\"totalElements\":0,\"totalPages\":0}";

    private int studentRows(FxRobot robot) {
        return robot.lookup("#studentsTable").queryAs(TableView.class).getItems().size();
    }

    private void search(FxRobot robot, String text) {
        robot.interact(() -> robot.lookup("#search").queryAs(TextField.class).setText(text));
        settle(robot);
    }

    @Test
    void searchNarrowsAndClearingRestoresTheFullList(FxRobot robot) {
        stub.on("GET", "/api/users", 200, ALL_STUDENTS);
        settle(robot);
        robot.interact(() -> robot.lookup("#search").queryAs(TextField.class).fireEvent(new javafx.event.ActionEvent()));
        settle(robot);
        assertThat(studentRows(robot)).isEqualTo(2);
        stub.on("GET", "/api/users", 200, ONE_STUDENT);
        search(robot, "ana");
        assertThat(studentRows(robot)).isEqualTo(1);
        assertThat(stub.lastRequest().query()).contains("q=ana");
        stub.on("GET", "/api/users", 200, ALL_STUDENTS);
        search(robot, "");
        assertThat(studentRows(robot)).isEqualTo(2);
        assertThat(stub.lastRequest().query()).doesNotContain("q=");
        stub.on("GET", "/api/users", 200, ONE_STUDENT);
        search(robot, "ana");
        stub.on("GET", "/api/users", 200, ALL_STUDENTS);
        robot.interact(() -> robot.lookup("#searchClear").queryAs(Button.class).fire());
        settle(robot);
        assertThat(studentRows(robot)).isEqualTo(2);
    }

    private static String student(int id, String username, String name, String number) {
        return STUDENT.replace("\"id\":9", "\"id\":" + id).replace("\"username\":\"ana\"", "\"username\":\"" + username + "\"")
                .replace("Ana Costa", name).replace("\"studentNumber\":\"100001\"", "\"studentNumber\":\"" + number + "\"")
                .replace("ana@ua.pt", username + "@ua.pt");
    }

    private static String page(String... students) {
        return "{\"items\":[" + String.join(",", students) + "],\"page\":0,\"size\":15,\"totalElements\":" + students.length
                + ",\"totalPages\":1}";
    }

    private void reopen(FxRobot robot) {
        robot.interact(() -> harness.context.navigator().refresh(null));
        settle(robot);
    }

    @Test
    void columnsSortByTheirHeader(FxRobot robot) {
        stub.on("GET", "/api/users", 200, page(student(9, "zed", "Zeca Zorro", "100009"), student(10, "bia", "Bia Alves", "100002")));
        reopen(robot);
        TableView<?> table = robot.lookup("#studentsTable").queryAs(TableView.class);
        robot.interact(() -> AdminTestKit.sort(table, "Name", true));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Bia Alves", "Zeca Zorro");
        robot.interact(() -> AdminTestKit.sort(table, "Name", false));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Zeca Zorro", "Bia Alves");
        robot.interact(() -> AdminTestKit.sort(table, "Number", true));
        assertThat(AdminTestKit.texts(table, "Number")).containsExactly("100002", "100009");
        assertThat(table.getColumns().stream().filter(c -> !c.getText().isEmpty()).allMatch(TableColumn::isSortable)).isTrue();
    }

    @Test
    void enrolledListHasAnEmptyStateAndASearch(FxRobot robot) {
        settle(robot);
        TableView<?> enrolled = robot.lookup("#enrolledTable").queryAs(TableView.class);
        assertThat(Tables.emptyText(enrolled)).contains("Nobody is enrolled yet");
        stub.on("GET", "/api/editions/7/students", 200, "[" + student(9, "zed", "Zeca Zorro", "100009") + ","
                + student(10, "bia", "Bia Alves", "100002") + "]");
        reopen(robot);
        enrolled = robot.lookup("#enrolledTable").queryAs(TableView.class);   // the screen is rebuilt on reopen
        assertThat(enrolled.getItems()).hasSize(2);
        robot.interact(() -> robot.lookup("#enrolledSearch").queryAs(TextField.class).setText("alves"));
        settle(robot);
        assertThat(AdminTestKit.texts(enrolled, "Name")).containsExactly("Bia Alves");
        robot.interact(() -> robot.lookup("#enrolledSearch").queryAs(TextField.class).setText("nobody"));
        settle(robot);
        assertThat(enrolled.getItems()).isEmpty();
        assertThat(Tables.emptyText(enrolled)).contains("No results for 'nobody'");
        robot.interact(() -> robot.lookup("#enrolledSearch").queryAs(TextField.class).setText(""));
        settle(robot);
        assertThat(enrolled.getItems()).hasSize(2);
    }

    @Test
    void emptyStudentListSaysWhatToDoNext(FxRobot robot) {
        stub.on("GET", "/api/users", 200, NO_STUDENTS);
        reopen(robot);
        assertThat(Tables.emptyText(robot.lookup("#studentsTable").queryAs(TableView.class))).contains("No students yet");
        assertThat(robot.lookup("Register the first student above, or import a class from Excel.").tryQuery()).isPresent();
    }

    private void fillRegistration(FxRobot robot) {
        AdminTestKit.setText(robot, "#studentNumber", "100777");
        AdminTestKit.setText(robot, "#fullName", "Rui Pires");
        AdminTestKit.setText(robot, "#email", "rui@ua.pt");
        AdminTestKit.setText(robot, "#username", "rui.pires");
        AdminTestKit.setText(robot, "#password", "Secret-123");
    }

    @Test
    void enterInTheRegistrationFormSaves(FxRobot robot) {
        stub.on("POST", "/api/users/students", 201, student(11, "rui.pires", "Rui Pires", "100777"));
        settle(robot);
        fillRegistration(robot);
        AdminTestKit.press(robot, "#password", KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().anyMatch(r -> r.method().equals("POST") && r.path().equals("/api/users/students"))).isTrue();
        assertThat(robot.lookup("#fullName").queryAs(TextField.class).getText()).isEmpty();
    }

    @Test
    void escapeWithUnsavedEditsAsksFirst(FxRobot robot) {
        settle(robot);
        fillRegistration(robot);
        AdminTestKit.pressAndWait(robot, "#fullName", KeyCode.ESCAPE);
        assertThat(AdminTestKit.dialogOpen(robot)).isTrue();
        AdminTestKit.answer(robot, "Cancel");   // stay in the form
        assertThat(robot.lookup("#fullName").queryAs(TextField.class).getText()).isEqualTo("Rui Pires");
        AdminTestKit.pressAndWait(robot, "#password", KeyCode.ESCAPE);
        assertThat(AdminTestKit.dialogOpen(robot)).isTrue();
        AdminTestKit.answer(robot, "Leave");
        assertThat(robot.lookup("#fullName").queryAs(TextField.class).getText()).isEmpty();
        assertThat(robot.lookup("#password").queryAs(javafx.scene.control.PasswordField.class).getText()).isEmpty();
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST"))).isEmpty();
    }

    @Test
    void noResultsOffersClearSearch(FxRobot robot) {
        settle(robot);
        stub.on("GET", "/api/users", 200, NO_STUDENTS);
        search(robot, "zzz");
        assertThat(studentRows(robot)).isZero();
        assertThat(robot.lookup("No results for 'zzz'").tryQuery()).isPresent();
        stub.on("GET", "/api/users", 200, ALL_STUDENTS);
        robot.interact(() -> robot.lookup("#clearSearch").queryAs(javafx.scene.control.Hyperlink.class).fire());
        settle(robot);
        assertThat(studentRows(robot)).isEqualTo(2);
        assertThat(robot.lookup("#search").queryAs(TextField.class).getText()).isEmpty();
    }
}
