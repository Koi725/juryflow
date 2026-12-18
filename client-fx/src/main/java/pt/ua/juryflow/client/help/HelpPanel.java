package pt.ua.juryflow.client.help;

import java.util.List;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.text.HelpContent;
import pt.ua.juryflow.client.common.ui.Screen;

/** The help panel (F1): what the current screen is for, who uses it, the steps, the shortcuts and the glossary. */
public class HelpPanel extends ScrollPane {

    private final VBox body = new VBox(10);

    public HelpPanel() {
        getStyleClass().add("help-panel");
        body.getStyleClass().add("help-body");
        setContent(body);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setId("help-panel");
    }

    public void show(Screen screen) {
        HelpContent.ScreenHelp help = HelpContent.forScreen(screen == null ? null : screen.helpKey());
        body.getChildren().setAll(
                styled(new Label("Help"), "help-kicker"),
                styled(new Label(help.title()), "help-title"),
                heading("About this screen"), paragraph(help.purpose()),
                heading("Who uses it"), paragraph(help.who()),
                heading("What to do here"));
        int number = 1;
        for (String step : help.steps()) {
            body.getChildren().add(paragraph(number++ + ".  " + step));
        }
        body.getChildren().addAll(new Separator(), heading("Keyboard shortcuts"), shortcuts(), new Separator(), heading("Glossary"));
        for (HelpContent.GlossaryEntry entry : HelpContent.glossary()) {
            body.getChildren().addAll(styled(new Label(entry.term()), "glossary-term"), paragraph(entry.definition()));
        }
    }

    private static GridPane shortcuts() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(6);
        int row = 0;
        for (List<String> pair : HelpContent.shortcuts()) {
            grid.addRow(row++, styled(new Label(pair.get(0)), "kbd"), paragraph(pair.get(1)));
        }
        return grid;
    }

    private static Label heading(String text) {
        return styled(new Label(text), "help-heading");
    }

    private static Label paragraph(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("help-text");
        return label;
    }

    private static Label styled(Label label, String styleClass) {
        label.getStyleClass().add(styleClass);
        return label;
    }
}
