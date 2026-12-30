package pt.ua.juryflow.client.defence;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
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
class DefenceSchedulingScreenTest {

    private static String prof(int id, String name) {
        return "{\"id\":" + id + ",\"username\":\"p" + id + "\",\"fullName\":\"" + name + "\",\"email\":\"p@x.pt\",\"role\":\"PROFESSOR\","
                + "\"admin\":false,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";
    }

    private static final String PROJECT = "{\"id\":5,\"editionId\":7,\"theme\":\"Smart campus\",\"summary\":\"s\",\"state\":\"DEFENCE_SCHEDULED\","
            + "\"members\":[],\"supervisor\":null,\"reviewComment\":null,\"createdAt\":\"2026-10-01T10:00:00Z\",\"updatedAt\":\"2026-10-01T10:00:00Z\"}";
    private static final String DEFENCE = "{\"projectId\":5,\"startsAt\":\"2027-03-20T10:30:00Z\",\"room\":\"B101\",\"durationMin\":60,"
            + "\"jury\":[{\"id\":1,\"fullName\":\"Ana\"},{\"id\":2,\"fullName\":\"Bruno\"},{\"id\":3,\"fullName\":\"Carla\"}]}";
    private static final String SESSION = "{\"projectId\":5,\"attendance\":[{\"person\":{\"id\":9,\"fullName\":\"Student One\"},\"role\":\"STUDENT\",\"present\":true},"
            + "{\"person\":{\"id\":1,\"fullName\":\"Ana\"},\"role\":\"JURY\",\"present\":false}],"
            + "\"times\":[{\"party\":\"Group\",\"plannedMin\":30,\"usedMin\":0}],"
            + "\"behaviour\":[{\"student\":{\"id\":9,\"fullName\":\"Student One\"},\"note\":\"\"}],\"closed\":false}";

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/professors", 200, "[" + prof(1, "Ana") + "," + prof(2, "Bruno") + "," + prof(3, "Carla") + "," + prof(4, "Diogo") + "]")
            .on("GET", "/api/defences", 200, "[{\"defence\":" + DEFENCE + ",\"project\":" + PROJECT + "}]")
            .on("GET", "/api/defences/jury", 200, "[{\"defence\":" + DEFENCE + ",\"project\":" + PROJECT + "}]")
            .on("GET", "/api/projects/supervised", 200, "[]")
            .on("GET", "/api/projects", 200, "[]")
            .on("GET", "/api/projects/5", 200, PROJECT)
            .on("GET", "/api/projects/5/defence", 200, DEFENCE)
            .on("PUT", "/api/projects/5/defence", 200, DEFENCE)
            .on("GET", "/api/projects/5/session", 200, SESSION)
            .on("PUT", "/api/projects/5/session", 200, SESSION);
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.DEFENCE_SCHEDULING, 5L);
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
    void schedulingFormLoadsTheCurrentDefenceAndExplainsBadInput(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#roomField").queryAs(TextField.class).getText()).isEqualTo("B101");
        assertThat(robot.lookup("#timeField").queryAs(TextField.class).getText()).isEqualTo("10:30");
        assertThat(robot.lookup("#jury2").queryAs(ComboBox.class).getValue()).isNotNull();
        robot.interact(() -> harness.snapshot("defence-scheduling"));
        robot.doubleClickOn("#roomField").write("x");
        robot.doubleClickOn("#durationField").write("10");
        robot.clickOn("#saveButton");
        assertThat(robot.lookup("#roomError").queryAs(Label.class).getText()).isEqualTo("Room must have 2 to 60 characters");
        assertThat(robot.lookup("#durationError").queryAs(Label.class).getText()).contains("15 to 180");
        assertThat(stub.requests().stream().filter(r -> r.method().equals("PUT"))).isEmpty();
    }

    @Test
    void savingSendsUtcDateTimeAndThreeJuryIds(FxRobot robot) {
        settle(robot);
        robot.clickOn("#saveButton");
        settle(robot);
        StubServer.Recorded put = stub.requests().stream().filter(r -> r.method().equals("PUT")).findFirst().orElseThrow();
        assertThat(put.bodyText()).contains("\"date\":\"2027-03-20\"", "\"time\":\"10:30\"", "\"room\":\"B101\"", "\"juryIds\":[1,2,3]");
    }

    @Test
    void juryDoubleBookedIsExplained(FxRobot robot) {
        stub.on("PUT", "/api/projects/5/defence", 409, "{\"code\":\"JURY_DOUBLE_BOOKED\",\"message\":\"busy\"}");
        settle(robot);
        robot.clickOn("#saveButton");
        settle(robot);
        assertThat(robot.lookup("A jury member has another defence at that time. Pick another time or another jury member.").tryQuery()).isPresent();
    }

    @Test
    void aDefendedProjectCannotBeRescheduledAndShowsABadge(FxRobot robot) {
        String defended = PROJECT.replace("DEFENCE_SCHEDULED", "CLOSED");
        stub.on("GET", "/api/defences", 200, "[{\"defence\":" + DEFENCE + ",\"project\":" + defended + "}]");
        stub.on("GET", "/api/projects/5", 200, defended);
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(robot.lookup("#formCard").queryAs(javafx.scene.layout.VBox.class).isVisible()).isFalse();
        assertThat(robot.lookup("Closed").tryQuery()).isPresent();
        robot.clickOn("Smart campus");
        settle(robot);
        assertThat(robot.lookup("#formCard").queryAs(javafx.scene.layout.VBox.class).isVisible()).isFalse();
    }

    @SuppressWarnings("unchecked")
    private javafx.scene.control.TableView<pt.ua.juryflow.client.defence.model.DefenceWithProjectResponse> overview(FxRobot robot) {
        return robot.lookup("#overview").queryAs(javafx.scene.control.TableView.class);
    }

    @Test
    void theOverviewSortsByAColumn(FxRobot robot) {
        String other = DEFENCE.replace("\"projectId\":5", "\"projectId\":6").replace("B101", "A001");
        stub.on("GET", "/api/defences", 200, "[{\"defence\":" + DEFENCE + ",\"project\":" + PROJECT + "},{\"defence\":" + other + ",\"project\":null}]");
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        var table = overview(robot);
        robot.interact(() -> pt.ua.juryflow.client.common.ui.Tables.sortBy(table, table.getColumns().get(2), true));
        assertThat(table.getItems().get(0).defence().room()).isEqualTo("A001");
        robot.interact(() -> pt.ua.juryflow.client.common.ui.Tables.sortBy(table, table.getColumns().get(2), false));
        assertThat(table.getItems().get(0).defence().room()).isEqualTo("B101");
    }

    @Test
    void withoutDefencesTheOverviewSaysWhatToDoNext(FxRobot robot) {
        stub.on("GET", "/api/defences", 200, "[]");
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(pt.ua.juryflow.client.common.ui.Tables.emptyText(overview(robot))).contains("No defence has been scheduled");
    }

    @Test
    void aFailedLoadOffersRetryAndRetryReloads(FxRobot robot) {
        stub.on("GET", "/api/defences", 500, "{\"code\":\"INTERNAL\",\"message\":\"x\"}");
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(robot.lookup("#retryButton").tryQuery()).isPresent();
        stub.on("GET", "/api/defences", 200, "[{\"defence\":" + DEFENCE + ",\"project\":" + PROJECT + "}]");
        robot.clickOn("#retryButton");
        settle(robot);
        assertThat(overview(robot).getItems()).hasSize(1);
    }

    @Test
    void theFormNamesTheLocalTimeZone(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#zoneHint").queryAs(Label.class).getText())
                .contains(java.time.ZoneId.systemDefault().getId()).contains("your computer's time zone");
    }
}
