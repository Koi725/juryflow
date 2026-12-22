package pt.ua.juryflow.client.shell;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.common.ui.Navigator;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.ScreenHarness;
import pt.ua.juryflow.client.support.StubServer;

/** Back and forward (buttons and keys), clickable breadcrumbs, Back to the list, the menu highlight, the minutes list. */
@ExtendWith(ApplicationExtension.class)
class NavigationHistoryTest {

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/defences/jury", 200, "[]");
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.MINUTES, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    @Test
    void theMinutesListIsRenamedAndExplainsWhenItIsEmpty(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#menu-minutes").queryAs(ToggleButton.class).getText()).isEqualTo("Defence minutes");
        assertThat(texts(robot)).contains(
                "Official record of each defence: attendance, time used and final grades. "
                        + "Becomes official when all jury members submit.",
                "No defence minutes yet", "Minutes appear here after a defence is scheduled.");
    }

    @Test
    void backIsHiddenOnTheFirstPageAndReturnsToThePreviousOne(FxRobot robot) {
        settle(robot);
        assertThat(backButton(robot).isVisible()).isFalse();
        robot.clickOn("#menu-grading-sheet");
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.GRADING_SHEET);
        assertThat(backButton(robot).isVisible()).isTrue();
        robot.clickOn("#backButton");
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.MINUTES);
        assertThat(backButton(robot).isVisible()).isFalse();
        assertThat(navigator().canGoForward()).isTrue();
    }

    @Test
    void keyboardShortcutsGoBackAndForward(FxRobot robot) {
        settle(robot);
        robot.clickOn("#menu-grading-sheet");
        settle(robot);
        robot.press(KeyCode.ALT, KeyCode.LEFT).release(KeyCode.LEFT, KeyCode.ALT);
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.MINUTES);
        robot.press(KeyCode.ALT, KeyCode.RIGHT).release(KeyCode.RIGHT, KeyCode.ALT);
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.GRADING_SHEET);
        robot.press(KeyCode.SHORTCUT, KeyCode.OPEN_BRACKET).release(KeyCode.OPEN_BRACKET, KeyCode.SHORTCUT);
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.MINUTES);
        robot.press(KeyCode.SHORTCUT, KeyCode.CLOSE_BRACKET).release(KeyCode.CLOSE_BRACKET, KeyCode.SHORTCUT);
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.GRADING_SHEET);
    }

    @Test
    void aDetailPageLinksBackToItsListAndHighlightsItInTheMenu(FxRobot robot) {
        settle(robot);
        robot.interact(() -> navigator().go(Screen.MINUTES, 5L));
        settle(robot);
        Hyperlink back = robot.lookup("#backToList").queryAs(Hyperlink.class);
        assertThat(back.getText()).isEqualTo("← Back to Defence minutes");
        assertThat(robot.lookup(".crumb-current").queryAs(Label.class).getText()).isEqualTo("Details");
        assertThat(robot.lookup("#menu-minutes").queryAs(ToggleButton.class).isSelected()).isTrue();
        robot.clickOn("#backToList");
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.MINUTES);
        assertThat(robot.lookup("#backToList").tryQuery()).isEmpty();
    }

    @Test
    void theMenuHighlightFollowsThePageAndClearsWhenNoItemMatches(FxRobot robot) {
        settle(robot);
        robot.interact(() -> navigator().go(Screen.PROJECT_STAFF, 5L));
        settle(robot);
        assertThat(robot.lookup("#menu-professor-dashboard").queryAs(ToggleButton.class).isSelected()).isTrue();
        robot.interact(() -> navigator().go(Screen.ACCOUNT, null));
        settle(robot);
        assertThat(robot.lookup(".menu-item").queryAllAs(ToggleButton.class)).noneMatch(ToggleButton::isSelected);
    }

    @Test
    void breadcrumbParentsAreLinks(FxRobot robot) {
        settle(robot);
        robot.interact(() -> navigator().go(Screen.GRADING_SHEET, 5L));
        settle(robot);
        assertThat(robot.lookup(".crumb-current").queryAs(Label.class).getText()).isEqualTo("Grading sheet");
        robot.clickOn("#crumb-parent");
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.GRADING_SHEET);
        assertThat(robot.lookup("#crumb-parent").tryQuery()).isEmpty();
        robot.clickOn("#crumb-group");
        settle(robot);
        assertThat(navigator().current()).isEqualTo(Screen.DEFENCE_SCHEDULING);
    }

    @Test
    void signingOutClearsTheHistory(FxRobot robot) {
        settle(robot);
        robot.clickOn("#menu-grading-sheet");
        settle(robot);
        assertThat(navigator().canGoBack()).isTrue();
        robot.interact(() -> navigator().showLogin(null));
        assertThat(navigator().canGoBack()).isFalse();
        assertThat(navigator().canGoForward()).isFalse();
    }

    private Navigator navigator() {
        return harness.context.navigator();
    }

    private static Button backButton(FxRobot robot) {
        return robot.lookup("#backButton").queryAs(Button.class);
    }

    private static java.util.List<String> texts(FxRobot robot) {
        return robot.lookup(".label").queryAll().stream().map(Node.class::cast)
                .filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
    }

    private static void settle(FxRobot robot) {
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
