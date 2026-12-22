package pt.ua.juryflow.client.common.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class TablesTest {

    @Start
    void start(Stage stage) {
        // The JavaFX toolkit only; the tables below are not shown.
    }

    private static List<String> texts(Node node) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (node instanceof Label label) {
            out.add(label.getText());
        }
        if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> out.addAll(texts(child)));
        }
        return out;
    }

    @Test
    void tooltipShowsTheFullTextButNotForBlanksOrDash() {
        Tooltip tooltip = new Tooltip();
        String longText = "A very long project theme that will not fit in a narrow column at all";
        assertThat(Tables.tooltipFor(longText, tooltip)).isSameAs(tooltip);
        assertThat(tooltip.getText()).isEqualTo(longText);
        assertThat(Tables.tooltipFor(" ", tooltip)).isNull();
        assertThat(Tables.tooltipFor(Formats.EMPTY, tooltip)).isNull();
        assertThat(Tables.tooltipFor(null, tooltip)).isNull();
    }

    @Test
    void textColumnsHaveTooltipCellsAndAMinimumWidth() {
        TableColumn<String, String> column = Tables.textColumn("Name", 200, s -> s);
        assertThat(column.getMinWidth()).isEqualTo(Tables.MIN_COLUMN_WIDTH);
        assertThat(column.getCellFactory().call(column)).isInstanceOf(Tables.TooltipCell.class);
        TableColumn<Instant, String> when = Tables.dateTimeColumn("When", 160, i -> i);
        assertThat(when.getCellValueFactory()).isNotNull();
    }

    @Test
    void buttonAndBadgeColumnsKeepTheirMinimumWhenFitted() {
        TableView<String> table = new TableView<>();
        TableColumn<String, String> text = Tables.textColumn("Project", 300, s -> s);
        TableColumn<String, String> badge = pt.ua.juryflow.client.workflow.Ui.nodeColumn("State", 170, Label::new);
        TableColumn<String, String> actions = pt.ua.juryflow.client.workflow.Ui.nodeColumn("", 120, Button::new);
        table.getColumns().addAll(List.of(text, badge, actions));
        Tables.fit(table);
        assertThat(text.getMinWidth()).isEqualTo(Tables.MIN_COLUMN_WIDTH);
        assertThat(badge.getMinWidth()).isEqualTo(130);
        assertThat(actions.getMinWidth()).isEqualTo(120);
    }

    @Test
    void placeholdersGoFromLoadingToErrorToLoadedEmpty(FxRobot robot) {
        AtomicInteger retries = new AtomicInteger();
        AtomicReference<TableView<String>> ref = new AtomicReference<>();
        robot.interact(() -> {
            TableView<String> table = new TableView<>();
            ScreenKit.placeholder(table, "No things yet.", "Add one above.");
            Tables.showLoading(table);
            assertThat(texts(table.getPlaceholder())).contains("Loading…");
            assertThat(((Parent) table.getPlaceholder()).getChildrenUnmodifiable()).anyMatch(n -> n instanceof ProgressIndicator);
            Tables.showError(table, "The server is not responding.", retries::incrementAndGet);
            assertThat(texts(table.getPlaceholder())).contains("The server is not responding.");
            Button retry = (Button) ((Parent) table.getPlaceholder()).getChildrenUnmodifiable().stream()
                    .filter(n -> n instanceof Button).findFirst().orElseThrow();
            assertThat(retry.getText()).isEqualTo("Retry");
            retry.fire();
            Tables.showLoaded(table);
            assertThat(texts(table.getPlaceholder())).contains("No things yet.");
            Tables.showEmpty(table, "No results for 'x'.");
            assertThat(texts(table.getPlaceholder())).containsExactly("No results for 'x'.");
            ref.set(table);
        });
        assertThat(retries.get()).isEqualTo(1);
        assertThat(ref.get().getColumnResizePolicy()).isNotNull();
    }
}
