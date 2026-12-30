package pt.ua.juryflow.client.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pt.ua.juryflow.client.common.config.AppConfig.Mode;

class ConnectionStoreTest {

    @TempDir
    Path tmp;

    @Test
    void nothingSavedIsEmpty() {
        assertThat(new ConnectionStore(tmp.resolve("user")).load()).isEmpty();
    }

    @Test
    void savesAndReloadsRemoteChoiceCreatingTheFolder() {
        ConnectionStore store = new ConnectionStore(tmp.resolve("user/JuryFlow"));
        store.save(ConnectionChoice.remote("https://juryflow.example.com/"));
        assertThat(Files.isRegularFile(tmp.resolve("user/JuryFlow").resolve(ConnectionStore.FILE_NAME))).isTrue();
        assertThat(store.load()).contains(ConnectionChoice.remote("https://juryflow.example.com"));
    }

    @Test
    void savesAndReloadsLocalChoiceAndReplacesAnEarlierOne() {
        ConnectionStore store = new ConnectionStore(tmp);
        store.save(ConnectionChoice.remote("https://juryflow.example.com"));
        store.save(ConnectionChoice.local());
        assertThat(store.load()).contains(ConnectionChoice.local());
    }

    @Test
    void corruptOrIncompleteFilesAreIgnored() throws IOException {
        ConnectionStore store = new ConnectionStore(tmp);
        Path file = tmp.resolve(ConnectionStore.FILE_NAME);
        for (String content : new String[] {"", "garbage", "mode=cloud", "mode=remote", "mode=remote\nserver.url=ftp://x",
                "mode=remote\nserver.url=   ", "mode=local\n\\u12"}) {
            Files.writeString(file, content);
            assertThat(store.load()).as(content).isEmpty();
        }
        Files.write(file, new byte[] {(byte) 0xff, (byte) 0xfe, 0x00, 0x01});
        assertThat(store.load()).isEmpty();
    }

    @Test
    void aDirectoryInPlaceOfTheFileIsIgnored() throws IOException {
        Files.createDirectories(tmp.resolve(ConnectionStore.FILE_NAME));
        assertThat(new ConnectionStore(tmp).load()).isEmpty();
    }

    @Test
    void refusesToSaveAnUnusableAddressAndSaysWhyInPlainWords() {
        ConnectionStore store = new ConnectionStore(tmp);
        assertThatThrownBy(() -> store.save(ConnectionChoice.remote("ftp://example.com"))).isInstanceOf(ConfigException.class);
        assertThat(store.load()).isEmpty();
    }

    @Test
    void unwritableFolderGivesAPlainError() throws IOException {
        Path blocker = Files.writeString(tmp.resolve("blocker"), "x");
        assertThatThrownBy(() -> new ConnectionStore(blocker).save(ConnectionChoice.local()))
                .isInstanceOf(ConfigException.class).hasMessageContaining("could not save");
    }

    @Test
    void clearForgetsTheChoice() {
        ConnectionStore store = new ConnectionStore(tmp);
        store.clear();
        store.save(ConnectionChoice.local());
        store.clear();
        assertThat(store.load()).isEmpty();
        assertThat(ConnectionChoice.local().mode()).isEqualTo(Mode.LOCAL);
    }
}
