package pt.ua.juryflow.audit;

import java.time.Clock;
import org.springframework.stereotype.Service;
import pt.ua.juryflow.auth.AuthenticatedUser;

/**
 * Called by the admin services after a change succeeded. It joins the caller's transaction, so a change that rolls
 * back leaves no record. Texts that are too long are shortened rather than failing the admin's change.
 */
@Service
public class AdminChangeRecorder {

    private final AdminChangeRepository repository;
    private final Clock clock;

    public AdminChangeRecorder(AdminChangeRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void record(AuthenticatedUser actor, AdminChangeKind kind, String targetType, Long targetId,
            String targetLabel, String summary) {
        if (actor == null) {
            throw new IllegalArgumentException("actor is required");
        }
        repository.save(AdminChange.of(
                actor.userId(), actor.username(), kind, targetType, targetId,
                shorten(targetLabel, AdminChange.TARGET_LABEL_MAX), shorten(summary, AdminChange.SUMMARY_MAX),
                clock.instant()));
    }

    private static String shorten(String text, int max) {
        if (text == null) {
            return null;
        }
        String value = text.strip();
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
