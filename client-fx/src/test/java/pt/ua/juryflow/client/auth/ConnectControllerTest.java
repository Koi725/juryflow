package pt.ua.juryflow.client.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.JuryFlowApp;
import pt.ua.juryflow.client.common.api.ConnectionCheck;
import pt.ua.juryflow.client.common.api.ConnectionProbe;
import pt.ua.juryflow.client.common.config.AppConfig.Mode;
import pt.ua.juryflow.client.common.config.ConnectionChoice;
import pt.ua.juryflow.client.common.config.ConnectionStore;
import pt.ua.juryflow.client.support.StubServer;

/** The connect view: the two choices, the four test results and the plain-http warning. */
@ExtendWith(ApplicationExtension.class)
class ConnectControllerTest {

    private final StubServer stub = new StubServer();
    private final List<ConnectionChoice> saved = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();
    private ConnectionStore store;
    private ConnectController controller;
    private volatile boolean agree = true;
    private volatile ConnectionCheck forced;

    @Start
    void start(Stage stage) throws IOException {
        store = new ConnectionStore(Files.createTempDirectory("juryflow-connect"));
        FXMLLoader loader = new FXMLLoader(JuryFlowApp.class.getResource(ConnectController.VIEW));
        Scene scene = JuryFlowApp.createScene();
        scene.setRoot(loader.load());
        controller = loader.getController();
        controller.setConfirmer((title, text, label) -> {
            warnings.add(text);
            return agree;
        });
        controller.init(store, new ConnectionProbe() {
            @Override
            public ConnectionCheck check(String baseUrl) {
                return forced != null ? forced : super.check(baseUrl);
            }
        }, null, saved::add);
        stage.setScene(scene);
        stage.show();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    @Test
    void firstScreenOffersTheTwoChoices(FxRobot robot) {
        assertThat(robot.lookup("#title").queryAs(Label.class).getText()).isEqualTo("Connect to JuryFlow");
        assertThat(robot.lookup("#localChoice").queryAs(RadioButton.class).getText()).isEqualTo("On this computer");
        assertThat(robot.lookup("#serverChoice").queryAs(RadioButton.class).getText()).isEqualTo("On a server");
        assertThat(robot.lookup("#localChoice").queryAs(RadioButton.class).isSelected()).isTrue();
        assertThat(robot.lookup("#addressBox").query().isVisible()).isFalse();
        robot.clickOn("#serverChoice");
        assertThat(robot.lookup("#addressBox").query().isVisible()).isTrue();
    }

    @Test
    void connectedIsSaidInPlainWords(FxRobot robot) {
        stub.on("GET", "/api/health", 200, "{\"status\":\"UP\",\"version\":\"1.2.1\"}");
        assertThat(test(robot, stub.baseUrl())).isEqualTo(ConnectionCheck.CONNECTED.message());
        assertThat(robot.lookup("#resultBox").query().getStyleClass()).contains("alert-success");
    }

    @Test
    void cannotReachIsSaidInPlainWords(FxRobot robot) throws IOException {
        int free;
        try (ServerSocket socket = new ServerSocket(0)) {
            free = socket.getLocalPort();
        }
        assertThat(test(robot, "http://127.0.0.1:" + free)).isEqualTo(ConnectionCheck.CANNOT_REACH.message());
        assertThat(robot.lookup("#resultBox").query().getStyleClass()).contains("alert-error");
    }

    @Test
    void anotherKindOfServerIsNotJuryFlow(FxRobot robot) {
        stub.on("GET", "/api/health", 200, "{\"hello\":\"world\"}");
        assertThat(test(robot, stub.baseUrl())).isEqualTo(ConnectionCheck.NOT_JURYFLOW.message());
    }

    @Test
    void certificateProblemIsSaidInPlainWords(FxRobot robot) {
        forced = ConnectionCheck.CERTIFICATE;
        assertThat(test(robot, "https://juryflow.example.com")).isEqualTo(ConnectionCheck.CERTIFICATE.message());
        assertThat(ConnectionCheck.CERTIFICATE.message()).contains("certificate");
    }

    @Test
    void aBadAddressIsExplainedNextToTheField(FxRobot robot) {
        robot.clickOn("#serverChoice");
        robot.clickOn("#address").write("juryflow.example.com");
        robot.clickOn("#testButton");
        WaitForAsyncUtils.waitForFxEvents();
        Label error = robot.lookup("#addressError").queryAs(Label.class);
        assertThat(error.isVisible()).isTrue();
        assertThat(error.getText()).contains("https://");
    }

    @Test
    void onThisComputerSavesLocal(FxRobot robot) {
        robot.clickOn("#saveButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(saved).containsExactly(ConnectionChoice.local());
        assertThat(store.load()).contains(ConnectionChoice.local());
        assertThat(warnings).isEmpty();
    }

    @Test
    void httpToAnotherComputerAsksFirst(FxRobot robot) {
        enter(robot, "http://192.168.1.20:8080");
        robot.clickOn("#saveButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).contains("does not use https").contains("password");
        assertThat(saved).containsExactly(ConnectionChoice.remote("http://192.168.1.20:8080"));
    }

    @Test
    void decliningTheHttpWarningSavesNothing(FxRobot robot) {
        agree = false;
        enter(robot, "http://192.168.1.20:8080");
        robot.clickOn("#saveButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(warnings).hasSize(1);
        assertThat(saved).isEmpty();
        assertThat(store.load()).isEmpty();
    }

    @Test
    void httpsAndLocalhostDoNotAsk(FxRobot robot) {
        enter(robot, "https://juryflow.example.com/");
        robot.clickOn("#saveButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(saved).containsExactly(ConnectionChoice.remote("https://juryflow.example.com"));
        assertThat(store.load().orElseThrow().mode()).isEqualTo(Mode.REMOTE);

        robot.interact(() -> ((javafx.scene.control.TextField) robot.lookup("#address").query()).setText("http://localhost:8080"));
        robot.clickOn("#saveButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(saved).hasSize(2);
        assertThat(warnings).isEmpty();
    }

    private void enter(FxRobot robot, String url) {
        robot.clickOn("#serverChoice");
        robot.clickOn("#address").write(url);
    }

    /** Chooses "On a server", types the address, presses Test connection and returns the sentence shown. */
    private String test(FxRobot robot, String url) {
        enter(robot, url);
        robot.clickOn("#testButton");
        Node box = robot.lookup("#resultBox").query();
        try {
            WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, box::isVisible);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("No result was shown", e);
        }
        return robot.lookup("#result").queryAs(Label.class).getText();
    }
}
