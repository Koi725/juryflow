package pt.ua.juryflow.client.common.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import pt.ua.juryflow.client.common.config.AppConfig.Mode;

/**
 * The connection the user chose, kept in {@code connection.properties} in the per-user folder
 * (see {@link ConfigLoader#userDir}). Writing there needs no administrator rights.
 */
public final class ConnectionStore {

    public static final String FILE_NAME = "connection.properties";

    private final Path file;

    public ConnectionStore(Path userDir) {
        this.file = userDir.resolve(FILE_NAME);
    }

    public static ConnectionStore forThisProcess() {
        return new ConnectionStore(ConfigLoader.forThisProcess().userDir());
    }

    /** The saved choice; empty when nothing is saved or the file cannot be understood. */
    public Optional<ConnectionChoice> load() {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        Properties props = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return Optional.empty();
        }
        String mode = props.getProperty("mode", "").trim().toLowerCase(Locale.ROOT);
        if (mode.equals("local")) {
            return Optional.of(ConnectionChoice.local());
        }
        if (mode.equals("remote")) {
            try {
                return Optional.of(ConnectionChoice.remote(ServerAddress.parse(props.getProperty("server.url")).url()));
            } catch (ConfigException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /** @throws ConfigException when the choice cannot be written */
    public void save(ConnectionChoice choice) {
        Properties props = new Properties();
        props.setProperty("mode", choice.mode() == Mode.LOCAL ? "local" : "remote");
        if (choice.mode() == Mode.REMOTE) {
            props.setProperty("server.url", ServerAddress.parse(choice.serverUrl()).url());
        }
        try {
            Files.createDirectories(file.getParent());
            try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                props.store(out, "JuryFlow connection chosen by this user");
            }
        } catch (IOException e) {
            throw new ConfigException("JuryFlow could not save your choice in " + file.getParent()
                    + ". Check that the folder can be written to.", e);
        }
    }

    /** Forgets the choice, so the next start asks again. */
    public void clear() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new ConfigException("JuryFlow could not forget your choice. Check that " + file + " can be changed.", e);
        }
    }
}
