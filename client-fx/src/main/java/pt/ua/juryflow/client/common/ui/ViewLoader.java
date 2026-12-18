package pt.ua.juryflow.client.common.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.AppContext;

/** Loads an FXML view, gives its controller the app context and wraps it in a ScreenFrame. */
public class ViewLoader {

    /** A loaded screen: the frame to show and its controller (null for a placeholder). */
    public record View(ScreenFrame frame, BaseController controller) {
    }

    private final AppContext context;

    public ViewLoader(AppContext context) {
        this.context = context;
    }

    /** Loads a view; {@code scroll} puts the content in a ScrollPane (shell screens). */
    public View load(String fxml, boolean scroll) {
        URL resource = ViewLoader.class.getResource(fxml);
        if (resource == null) {
            return placeholder(fxml);
        }
        FXMLLoader loader = new FXMLLoader(resource);
        Parent root;
        try {
            root = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + fxml, e);
        }
        ScreenFrame frame = new ScreenFrame(scroll ? scrollable(root) : root);
        BaseController controller = loader.getController();
        if (controller != null) {
            controller.attach(context, frame);
        }
        return new View(frame, controller);
    }

    private static ScrollPane scrollable(Parent root) {
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("screen-scroll");
        return scroll;
    }

    /** Shown for a screen whose view does not exist yet. */
    private static View placeholder(String fxml) {
        Label title = new Label("This screen is not available yet");
        title.getStyleClass().add("page-title");
        Label detail = new Label(fxml);
        detail.getStyleClass().add("muted");
        VBox box = new VBox(8, title, detail);
        box.getStyleClass().add("screen");
        return new View(new ScreenFrame(box), null);
    }
}
