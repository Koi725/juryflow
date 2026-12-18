package pt.ua.juryflow.client.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GuiCheckOptionsTest {

    private static final Map<String, String> ENV = Map.of(
            "JURYFLOW_CHECK_STUDENT", "ana", "JURYFLOW_CHECK_PROFESSOR", "rui", "JURYFLOW_CHECK_PASSWORD", "secret-123");

    @Test
    void absentOptionMeansNoCheck() {
        assertTrue(GuiCheckOptions.parse(List.of("--config=x"), ENV).isEmpty());
        assertTrue(GuiCheckOptions.parse(List.of(), Map.of()).isEmpty());
    }

    @Test
    void readsFolderAndAccounts() {
        GuiCheckOptions o = GuiCheckOptions.parse(List.of("--gui-check=out/shots"), ENV).orElseThrow();
        assertEquals(Path.of("out/shots"), o.outputDir());
        assertEquals("ana", o.student());
        assertEquals("rui", o.professor());
        assertEquals("secret-123", o.password());
    }

    @Test
    void incompleteOptionFails() {
        assertThrows(IllegalArgumentException.class, () -> GuiCheckOptions.parse(List.of("--gui-check="), ENV));
        assertThrows(IllegalArgumentException.class, () -> GuiCheckOptions.parse(List.of("--gui-check=x"), Map.of()));
    }

    @Test
    void screenshotNamesAreOrderedPngs() {
        assertEquals(6, GuiCheckOptions.SCREENSHOTS.size());
        assertTrue(GuiCheckOptions.SCREENSHOTS.stream().allMatch(n -> n.matches("\\d\\d-[a-z-]+\\.png")));
        assertEquals(GuiCheckOptions.SCREENSHOTS.stream().sorted().toList(), GuiCheckOptions.SCREENSHOTS);
    }
}
