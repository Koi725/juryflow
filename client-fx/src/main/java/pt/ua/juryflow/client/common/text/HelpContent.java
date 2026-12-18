package pt.ua.juryflow.client.common.text;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import java.util.Map;

/** The help panel's copy: one entry per screen, the shortcuts and the glossary. */
public final class HelpContent {

    public record ScreenHelp(String title, String purpose, String who, List<String> steps) {
    }

    public record GlossaryEntry(String term, String definition) {
    }

    private record Document(ScreenHelp fallback, List<List<String>> shortcuts, Map<String, ScreenHelp> screens,
                            List<GlossaryEntry> glossary) {
    }

    private static final Document DOCUMENT = TextResources.read("help.json", new TypeReference<>() { });

    private HelpContent() {
    }

    public static ScreenHelp forScreen(String helpKey) {
        return helpKey == null ? DOCUMENT.fallback() : DOCUMENT.screens().getOrDefault(helpKey, DOCUMENT.fallback());
    }

    /** Pairs of key and meaning. */
    public static List<List<String>> shortcuts() {
        return DOCUMENT.shortcuts();
    }

    public static List<GlossaryEntry> glossary() {
        return DOCUMENT.glossary();
    }
}
