package pt.ua.juryflow.client.common.ui;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import pt.ua.juryflow.client.common.api.DownloadedFile;

/** Saves a downloaded file through the native Save dialog. */
public final class FileSaver {

    private FileSaver() {
    }

    /** Asks where to save; empty when the person cancelled. */
    public static Optional<Path> save(Window owner, DownloadedFile file) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save " + file.fileName());
        chooser.setInitialFileName(file.fileName());
        String extension = extensionOf(file.fileName());
        if (!extension.isEmpty()) {
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(extension.toUpperCase() + " file", "*." + extension));
        }
        File target = chooser.showSaveDialog(owner);
        if (target == null) {
            return Optional.empty();
        }
        return Optional.of(write(target.toPath(), file));
    }

    /** Asks where to save, saves, and tells the person where the file went; empty when cancelled. */
    public static Optional<Path> saveAndConfirm(Window owner, DownloadedFile file) {
        Optional<Path> saved = save(owner, file);
        saved.ifPresent(path -> Dialogs.info(owner, "File saved", savedMessage(path)));
        return saved;
    }

    /** "Saved to /home/ana/minutes.pdf" */
    public static String savedMessage(Path path) {
        return "Saved to " + path.toAbsolutePath();
    }

    /** Writes the file without a dialog (also used by tests). */
    public static Path write(Path target, DownloadedFile file) {
        try {
            return Files.write(target, file.content());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + target, e);
        }
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase();
    }
}
