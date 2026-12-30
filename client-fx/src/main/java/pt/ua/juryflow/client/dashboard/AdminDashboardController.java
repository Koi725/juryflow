package pt.ua.juryflow.client.dashboard;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.admin.model.LoginAuditResponse;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.CourseResponse;
import pt.ua.juryflow.client.common.model.EditionResponse;
import pt.ua.juryflow.client.common.model.PageResponse;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.workflow.Ui;

/** The administrator's home: what needs doing first (editions, accounts, failed sign-ins), then the totals. */
public class AdminDashboardController extends BaseController {

    private static final int PAGE = 200;
    private static final Duration RECENT = Duration.ofHours(24);

    /** Everything the dashboard reads; the sign-in activity is optional, so its failure leaves it empty. */
    record Loaded(int editions, List<EditionResponse> emptyEditions, long students, long studentsWithTemporaryPassword,
                  long professors, long failedSignIns) {
    }

    @FXML
    private Label title;
    @FXML
    private VBox needsNow;
    @FXML
    private HBox stats;

    @Override
    public void onShow(Object param) {
        title.setText("Welcome, " + NeedsNow.firstName(app.session().user().fullName()));
        clearMessages();
        run(this::load, this::render);
    }

    private Loaded load() {
        List<EditionResponse> editions = new ArrayList<>();
        for (CourseResponse course : app.services().editionAdmin().courses()) {
            editions.addAll(app.services().editionAdmin().editions(course.id()));
        }
        List<EditionResponse> empty = new ArrayList<>();
        for (EditionResponse edition : editions) {
            if (app.services().editionAdmin().students(edition.id()).isEmpty()) {
                empty.add(edition);
            }
        }
        PageResponse<UserResponse> students = app.services().users().list(Role.STUDENT, true, null, 0, PAGE);
        long temporary = students.items().stream().filter(UserResponse::mustChangePassword).count();
        PageResponse<UserResponse> professors = app.services().users().list(Role.PROFESSOR, true, null, 0, 1);
        return new Loaded(editions.size(), empty, students.totalElements(), temporary,
                professors.totalElements(), failedSignIns());
    }

    private long failedSignIns() {
        try {
            Instant since = Instant.now().minus(RECENT);
            return app.services().audit().logins(0, 50).items().stream()
                    .filter(a -> !a.success() && a.at() != null && a.at().isAfter(since)).count();
        } catch (ApiException e) {
            return 0;
        }
    }

    private void render(Loaded loaded) {
        needsNow.getChildren().setAll(NeedsNow.card(items(loaded),
                item -> app.navigator().go(item.screen(), item.param()), emptyState()));
        stats.getChildren().setAll(
                Ui.stat(String.valueOf(loaded.editions()), "Editions"),
                Ui.stat(String.valueOf(loaded.students()), "Active students"),
                Ui.stat(String.valueOf(loaded.professors()), "Active professors"),
                Ui.stat(String.valueOf(loaded.failedSignIns()), "Failed sign-ins in 24 hours"));
    }

    /** The to-do list, most important first. */
    static List<NeedsNow.Item> items(Loaded loaded) {
        List<NeedsNow.Item> items = new ArrayList<>();
        if (loaded.editions() == 0) {
            items.add(new NeedsNow.Item("No edition yet", "Create the course edition students will join.",
                    "Create an edition", Screen.EDITION_ADMIN, null));
        }
        for (EditionResponse edition : loaded.emptyEditions()) {
            items.add(new NeedsNow.Item("No students enrolled", edition.label(),
                    "Enrol students", Screen.STUDENTS_ADMIN, null));
        }
        if (loaded.professors() == 0) {
            items.add(new NeedsNow.Item("No active professor", "Add the professors who evaluate and supervise.",
                    "Add professors", Screen.PROFESSORS_ADMIN, null));
        }
        if (loaded.studentsWithTemporaryPassword() > 0) {
            items.add(new NeedsNow.Item(NeedsNow.plural(loaded.studentsWithTemporaryPassword(), "student has",
                    "students have") + " not chosen a password yet", "They sign in with the temporary password.",
                    "Open students", Screen.STUDENTS_ADMIN, null));
        }
        if (loaded.failedSignIns() > 0) {
            items.add(new NeedsNow.Item(NeedsNow.plural(loaded.failedSignIns(), "failed sign-in", "failed sign-ins"),
                    "In the last 24 hours.", "See login activity", Screen.LOGIN_ACTIVITY, null));
        }
        return items;
    }

    private VBox emptyState() {
        return Ui.emptyState(NeedsNow.NOTHING,
                "Everything is in order. Next, add students to an edition or check who signed in lately.",
                Ui.button("Open editions", "button-primary", () -> app.navigator().go(Screen.EDITION_ADMIN, null)),
                Ui.button("Open login activity", "button-ghost", () -> app.navigator().go(Screen.LOGIN_ACTIVITY, null)));
    }
}
