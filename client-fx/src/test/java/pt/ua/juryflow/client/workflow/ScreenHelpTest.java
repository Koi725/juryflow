package pt.ua.juryflow.client.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.text.HelpContent;
import pt.ua.juryflow.client.common.text.HelpContent.ScreenHelp;
import pt.ua.juryflow.client.common.ui.Screen;

/** F1 help: every screen has its own entry, and the entry names what the screen is for. */
class ScreenHelpTest {

    /** The primary action of each screen, as the help must word it. */
    private static final Map<String, String> PRIMARY_ACTION = Map.ofEntries(
            Map.entry("studentDashboard", "Submit"),
            Map.entry("proposalForm", "Submit the proposal"),
            Map.entry("projectDetail", "Submit deliverable"),
            Map.entry("deliverableSubmission", "Submit"),
            Map.entry("professorDashboard", "Open"),
            Map.entry("proposalReview", "Submit decision"),
            Map.entry("deliverableReview", "Acknowledge"),
            Map.entry("defenceScheduling", "Save"),
            Map.entry("defenceSession", "Close the session"),
            Map.entry("gradingSheet", "Submit your scores"),
            Map.entry("minutesPreview", "Download the PDF"),
            Map.entry("editionComparison", "Choose a course"),
            Map.entry("projectDetailStaff", "Change supervisor"),
            Map.entry("adminDashboard", "What needs me now"),
            Map.entry("editionAdmin", "Create"),
            Map.entry("studentsAdmin", "Enrol"),
            Map.entry("professorsAdmin", "Create a professor"),
            Map.entry("loginActivity", "Search"),
            Map.entry("account", "Save new password"));

    private static String text(ScreenHelp help) {
        return help.purpose() + "\n" + String.join("\n", help.steps());
    }

    @Test
    void everyScreenHasItsOwnHelpEntryMentioningItsPrimaryAction() {
        ScreenHelp fallback = HelpContent.forScreen(null);
        for (Screen screen : Screen.values()) {
            String key = screen.helpKey();
            assertThat(PRIMARY_ACTION).as("primary action of " + screen).containsKey(key);
            ScreenHelp help = HelpContent.forScreen(key);
            assertThat(help).as("help of " + key).isNotSameAs(fallback);
            assertThat(help.title()).as("title of " + key).isNotBlank();
            assertThat(help.purpose()).as("purpose of " + key).isNotBlank();
            assertThat(help.who()).as("who of " + key).isNotBlank();
            assertThat(help.steps()).as("steps of " + key).isNotEmpty().allSatisfy(s -> assertThat(s).isNotBlank());
            assertThat(text(help)).as("primary action in help of " + key).contains(PRIMARY_ACTION.get(key));
        }
    }

    @Test
    void gradingHelpExplainsFormulaConfirmationAndLock() {
        String text = text(HelpContent.forScreen(Screen.GRADING_SHEET.helpKey()));
        assertThat(text).contains("0 to 20").contains("live").contains("confirm").contains("cannot be changed");
    }

    @Test
    void minutesHelpExplainsWhereThePdfIsSavedAndRetry() {
        String text = text(HelpContent.forScreen(Screen.MINUTES.helpKey()));
        assertThat(text).contains("where to save").contains("Retry");
    }

    @Test
    void listAndFormScreensExplainSearchSortingAndKeys() {
        for (Screen screen : new Screen[] {Screen.STUDENTS_ADMIN, Screen.PROFESSORS_ADMIN, Screen.EDITION_ADMIN}) {
            String text = text(HelpContent.forScreen(screen.helpKey()));
            assertThat(text).as(screen.name()).contains("sort").contains("search").contains("Escape");
        }
    }
}
