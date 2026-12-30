package pt.ua.juryflow.client.admin;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.control.TextField;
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
class ProfessorsAdminScreenTest {

    private static String prof(int id, String name, boolean admin) {
        return "{\"id\":" + id + ",\"username\":\"u" + id + "\",\"fullName\":\"" + name + "\",\"email\":\"u" + id + "@ua.pt\",\"role\":\"PROFESSOR\","
                + "\"admin\":" + admin + ",\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";
    }

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/users", 200, "{\"items\":[" + prof(5, "Marta Silva", true) + "," + prof(6, "Paulo Reis", false) + "],"
                    + "\"page\":0,\"size\":100,\"totalElements\":2,\"totalPages\":1}")
            .on("PUT", "/api/users/6/admin", 200, prof(6, "Paulo Reis", true));
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.PROFESSORS_ADMIN, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private void settle(FxRobot robot) {
        robot.sleep(400);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void ownRowHasNoRevokeAndOthersCanBeGrantedAdmin(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#admin-5").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#active-5").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#admin-6").queryAs(Button.class).getText()).isEqualTo("Grant admin");
        robot.interact(() -> harness.snapshot("professors-admin"));
        robot.clickOn("#admin-6");
        settle(robot);
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        StubServer.Recorded put = stub.requests().stream().filter(r -> r.method().equals("PUT")).findFirst().orElseThrow();
        assertThat(put.bodyText()).isEqualTo("{\"admin\":true}");
    }

    @Test
    void lastAdminIsExplained(FxRobot robot) {
        stub.on("PUT", "/api/users/6/admin", 409, "{\"code\":\"LAST_ADMIN\",\"message\":\"last\"}");
        settle(robot);
        robot.clickOn("#admin-6");
        settle(robot);
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        assertThat(robot.lookup("The last active administrator cannot be removed.").tryQuery()).isPresent();
    }

    private static final String ONE = "{\"items\":[" + prof(5, "Marta Silva", true) + "],\"page\":0,\"size\":100,\"totalElements\":1,\"totalPages\":1}";
    private static final String ALL = "{\"items\":[" + prof(5, "Marta Silva", true) + "," + prof(6, "Paulo Reis", false) + "],\"page\":0,\"size\":100,\"totalElements\":2,\"totalPages\":1}";
    private static final String NONE = "{\"items\":[],\"page\":0,\"size\":100,\"totalElements\":0,\"totalPages\":0}";

    private int rows(FxRobot robot) {
        return robot.lookup("#table").queryAs(TableView.class).getItems().size();
    }

    private void type(FxRobot robot, String text) {
        robot.interact(() -> robot.lookup("#search").queryAs(TextField.class).setText(text));
        settle(robot);
    }

    @Test
    void searchNarrowsAndEmptyingTheFieldRestoresTheFullList(FxRobot robot) {
        settle(robot);
        assertThat(rows(robot)).isEqualTo(2);
        stub.on("GET", "/api/users", 200, ONE);
        type(robot, "Marta");
        assertThat(rows(robot)).isEqualTo(1);
        assertThat(stub.lastRequest().query()).contains("q=Marta");
        stub.on("GET", "/api/users", 200, ALL);
        type(robot, "");
        assertThat(rows(robot)).isEqualTo(2);
        assertThat(stub.lastRequest().query()).doesNotContain("q=");
    }

    @Test
    void enterSearchesAndClearButtonRestoresTheFullList(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#searchClear").queryAs(Button.class).isVisible()).isFalse();
        stub.on("GET", "/api/users", 200, ONE);
        robot.clickOn("#search").write("Marta").type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        assertThat(rows(robot)).isEqualTo(1);
        assertThat(robot.lookup("#searchClear").queryAs(Button.class).isVisible()).isTrue();
        stub.on("GET", "/api/users", 200, ALL);
        robot.clickOn("#searchClear");
        settle(robot);
        assertThat(rows(robot)).isEqualTo(2);
        assertThat(robot.lookup("#search").queryAs(TextField.class).getText()).isEmpty();
        assertThat(robot.lookup("#searchClear").queryAs(Button.class).isVisible()).isFalse();
    }

    @Test
    void noResultsOffersClearSearch(FxRobot robot) {
        settle(robot);
        stub.on("GET", "/api/users", 200, NONE);
        type(robot, "zzz");
        assertThat(rows(robot)).isZero();
        assertThat(robot.lookup("No results for 'zzz'").tryQuery()).isPresent();
        stub.on("GET", "/api/users", 200, ALL);
        robot.clickOn("#clearSearch");
        settle(robot);
        assertThat(rows(robot)).isEqualTo(2);
        assertThat(robot.lookup("No results for 'zzz'").tryQuery()).isEmpty();
    }

    @Test
    void columnsSortByTheirHeader(FxRobot robot) {
        settle(robot);
        TableView<?> table = robot.lookup("#table").queryAs(TableView.class);
        robot.interact(() -> AdminTestKit.sort(table, "Name", true));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Marta Silva", "Paulo Reis");
        robot.interact(() -> AdminTestKit.sort(table, "Name", false));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Paulo Reis", "Marta Silva");
        robot.interact(() -> AdminTestKit.sort(table, "Role", true));
        assertThat(AdminTestKit.texts(table, "Role")).containsExactly("Administrator", "Professor");
        assertThat(table.getColumns().stream().filter(c -> !c.getText().equals("Actions")).allMatch(TableColumn::isSortable)).isTrue();
    }

    @Test
    void emptyFormShowsFieldErrorsNextToTheFields(FxRobot robot) {
        settle(robot);
        robot.clickOn("#createButton");
        assertThat(robot.lookup("#fullNameError").queryAs(Label.class).getText()).isEqualTo("Full name is required (at most 200 characters)");
        assertThat(robot.lookup("#emailError").queryAs(Label.class).getText()).isEqualTo("Enter a valid email address");
        assertThat(robot.lookup("#usernameError").queryAs(Label.class).getText()).isEqualTo("3 to 64 characters: letters, digits, . _ -");
        assertThat(robot.lookup("#passwordError").queryAs(Label.class).getText()).isEqualTo("8 to 72 characters");
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST"))).isEmpty();
    }

    private void fillForm(FxRobot robot) {
        AdminTestKit.setText(robot, "#fullName", "Rita Lopes");
        AdminTestKit.setText(robot, "#email", "rita@ua.pt");
        AdminTestKit.setText(robot, "#username", "rita.lopes");
        AdminTestKit.setText(robot, "#password", "Secret-123");
    }

    @Test
    void enterInTheFormSaves(FxRobot robot) {
        stub.on("POST", "/api/users/professors", 201, prof(8, "Rita Lopes", false));
        settle(robot);
        fillForm(robot);
        AdminTestKit.press(robot, "#password", KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().anyMatch(r -> r.method().equals("POST") && r.path().equals("/api/users/professors"))).isTrue();
        assertThat(robot.lookup("#fullName").queryAs(TextField.class).getText()).isEmpty();
    }

    @Test
    void escapeWithUnsavedEditsAsksFirst(FxRobot robot) {
        settle(robot);
        AdminTestKit.setText(robot, "#fullName", "Rita Lopes");
        AdminTestKit.pressAndWait(robot, "#fullName", KeyCode.ESCAPE);
        assertThat(AdminTestKit.dialogOpen(robot)).isTrue();
        AdminTestKit.answer(robot, "Cancel");   // stay in the form
        assertThat(robot.lookup("#fullName").queryAs(TextField.class).getText()).isEqualTo("Rita Lopes");
        AdminTestKit.pressAndWait(robot, "#fullName", KeyCode.ESCAPE);
        assertThat(AdminTestKit.dialogOpen(robot)).isTrue();
        AdminTestKit.answer(robot, "Leave");
        assertThat(robot.lookup("#fullName").queryAs(TextField.class).getText()).isEmpty();
    }

    @Test
    void escapeOnACleanFormDoesNotAsk(FxRobot robot) {
        settle(robot);
        AdminTestKit.press(robot, "#fullName", KeyCode.ESCAPE);
        settle(robot);
        assertThat(AdminTestKit.dialogOpen(robot)).isFalse();
    }

    @Test
    void emptyListWithoutSearchKeepsTheNormalEmptyState(FxRobot robot) {
        settle(robot);
        stub.on("GET", "/api/users", 200, NONE);
        type(robot, "x");
        type(robot, "");
        assertThat(robot.lookup("No professors yet").tryQuery()).isPresent();
        assertThat(robot.lookup("#clearSearch").tryQuery()).isEmpty();
    }
}
