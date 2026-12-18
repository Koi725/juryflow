package pt.ua.juryflow.demo;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Gives demo projects a believable past. The projects are created through the real services (so every rule was applied),
 * which stamps everything with "now"; this class then moves the timestamps of ONE project (or one edition) back in time.
 * It never changes states, grades or any other value.
 * <p>
 * Two append-only tables have triggers that refuse updates (project_events, final_grades). The triggers are disabled for
 * the duration of one transaction and enabled again before it commits (DDL is transactional in PostgreSQL), so nobody else
 * ever sees the tables unprotected.
 */
@Component
@Profile("demo")
public class DemoTimeline {

    private static final Duration DAY = Duration.ofDays(1);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public DemoTimeline(JdbcTemplate jdbc, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    /** A finished past edition: its creation time and the deadlines of its milestones (by position). */
    public void pastEdition(long editionId, Instant createdAt, List<Instant> deadlines) {
        transaction.executeWithoutResult(status -> {
            jdbc.update("update editions set created_at = ?, updated_at = ? where id = ?", ts(createdAt), ts(createdAt), editionId);
            List<Long> milestones = jdbc.queryForList(
                    "select id from milestones where edition_id = ? order by position, id", Long.class, editionId);
            for (int i = 0; i < milestones.size() && i < deadlines.size(); i++) {
                jdbc.update("update milestones set deadline = ?, created_at = ?, updated_at = ? where id = ?",
                        ts(deadlines.get(i)), ts(createdAt), ts(createdAt), milestones.get(i));
            }
            jdbc.update("update edition_students set created_at = ?, updated_at = ? where edition_id = ?", ts(createdAt), ts(createdAt), editionId);
        });
    }

    /**
     * @param proposedAt   when the proposal was submitted
     * @param decisionDays days from the proposal to the decision (approval, rejection, change request)
     * @param defenceAt    when the defence took place; null when it did not (yet)
     * @param workEnd      the latest time of the work done before the defence (or of the last action when there is none)
     */
    public void retime(long projectId, Instant proposedAt, int decisionDays, Instant defenceAt, Instant workEnd) {
        transaction.executeWithoutResult(status -> {
            jdbc.execute("alter table project_events disable trigger trg_project_events_append_only");
            jdbc.execute("alter table final_grades disable trigger trg_final_grades_immutable");
            try {
                doRetime(projectId, proposedAt, decisionDays, defenceAt, workEnd);
            } finally {
                jdbc.execute("alter table project_events enable trigger trg_project_events_append_only");
                jdbc.execute("alter table final_grades enable trigger trg_final_grades_immutable");
            }
        });
    }

    private void doRetime(long projectId, Instant proposedAt, int decisionDays, Instant defenceAt, Instant workEnd) {
        Instant decisionAt = proposedAt.plus(DAY.multipliedBy(decisionDays));
        List<Long> eventIds = new ArrayList<>();
        List<String> actions = new ArrayList<>();
        jdbc.query("select id, action from project_events where project_id = ? order by id", rs -> {
            eventIds.add(rs.getLong("id"));
            actions.add(rs.getString("action"));
        }, projectId);

        boolean held = defenceAt != null;
        Instant spreadStart = decisionAt.plus(DAY.multipliedBy(7));
        Instant spreadEnd = held ? defenceAt.minus(DAY.multipliedBy(25)) : workEnd.minus(DAY.multipliedBy(3));
        if (!spreadEnd.isAfter(spreadStart)) {
            spreadStart = decisionAt.plus(Duration.ofHours(6));
            spreadEnd = workEnd.isAfter(spreadStart.plus(DAY)) ? workEnd : spreadStart.plus(DAY.multipliedBy(10));
        }
        int others = 0;
        for (String action : actions) {
            if (isSpread(action)) {
                others++;
            }
        }

        Instant[] times = new Instant[eventIds.size()];
        List<Instant> deliverableTimes = new ArrayList<>();
        List<Instant> reviewTimes = new ArrayList<>();
        List<Instant> gradingTimes = new ArrayList<>();
        int spreadIndex = 0;
        Instant lastDeliverable = spreadStart;
        Instant last = proposedAt;
        for (int i = 0; i < times.length; i++) {
            String action = actions.get(i);
            Instant at;
            if (action.equals("Submitted proposal") || action.equals("Resubmitted proposal")) {
                at = proposedAt;
            } else if (action.equals("Started evaluation")) {
                at = proposedAt.plus(DAY);
            } else if (action.equals("Approved proposal") || action.equals("Rejected proposal") || action.equals("Requested changes")) {
                at = decisionAt;
            } else if (action.startsWith("Assigned supervisor")) {
                at = decisionAt.plus(Duration.ofMinutes(5));
            } else if (action.equals("Scheduled defence") || action.equals("Rescheduled defence")) {
                at = held ? defenceAt.minus(DAY.multipliedBy(21)) : workEnd;
            } else if (action.equals("Closed defence session")) {
                at = defenceAt.plus(Duration.ofMinutes(45));
            } else if (action.equals("Submitted jury scores") || action.startsWith("All jury members submitted")) {
                at = defenceAt.plus(DAY.multipliedBy(gradingTimes.size() + 1)).plus(Duration.ofHours(3));
                gradingTimes.add(at);
            } else if (action.equals("Closed project")) {
                at = (gradingTimes.isEmpty() ? defenceAt : gradingTimes.get(gradingTimes.size() - 1)).plus(DAY.multipliedBy(2));
            } else if (action.startsWith("Commented on ") || action.startsWith("Acknowledged ")) {
                at = lastDeliverable.plus(DAY);
                reviewTimes.add(at);
            } else {
                spreadIndex++;
                at = spreadStart.plus(Duration.between(spreadStart, spreadEnd).dividedBy(others + 1).multipliedBy(spreadIndex));
                lastDeliverable = at;
                if (action.startsWith("Submitted ") || action.startsWith("Replaced ")) {
                    deliverableTimes.add(at);
                }
            }
            if (at.isBefore(last)) {
                at = last;
            }
            times[i] = at;
            last = at;
        }
        for (int i = 0; i < times.length; i++) {
            jdbc.update("update project_events set created_at = ? where id = ?", ts(times[i]), eventIds.get(i));
        }
        jdbc.update("update projects set created_at = ?, updated_at = ? where id = ?", ts(proposedAt), ts(last), projectId);
        jdbc.update("update project_members set created_at = ?, updated_at = ? where project_id = ?", ts(proposedAt), ts(proposedAt), projectId);

        List<Long> deliverableIds = jdbc.queryForList("select id from deliverables where project_id = ? order by id", Long.class, projectId);
        for (int i = 0; i < deliverableIds.size() && i < deliverableTimes.size(); i++) {
            jdbc.update("update deliverables set submitted_at = ? where id = ?", ts(deliverableTimes.get(i)), deliverableIds.get(i));
        }
        List<Long> reviewIds = jdbc.queryForList("""
                select r.id from deliverable_reviews r join deliverables d on d.id = r.deliverable_id
                where d.project_id = ? order by r.id
                """, Long.class, projectId);
        for (int i = 0; i < reviewIds.size() && i < reviewTimes.size(); i++) {
            jdbc.update("update deliverable_reviews set created_at = ? where id = ?", ts(reviewTimes.get(i)), reviewIds.get(i));
        }

        List<Long> defenceIds = jdbc.queryForList("select id from defences where project_id = ?", Long.class, projectId);
        for (Long defenceId : defenceIds) {
            Instant scheduledAt = held ? defenceAt.minus(DAY.multipliedBy(21)) : workEnd;
            if (held) {
                jdbc.update("update defences set starts_at = ? where id = ?", ts(defenceAt), defenceId);
            }
            jdbc.update("update defences set created_at = ?, updated_at = ? where id = ?", ts(scheduledAt), ts(scheduledAt), defenceId);
            jdbc.update("update defence_jury set created_at = ?, updated_at = ? where defence_id = ?", ts(scheduledAt), ts(scheduledAt), defenceId);
            if (held) {
                jdbc.update("update defence_sessions set created_at = ?, updated_at = ?, closed_at = ? where defence_id = ?",
                        ts(defenceAt), ts(defenceAt.plus(Duration.ofMinutes(45))), ts(defenceAt.plus(Duration.ofMinutes(45))), defenceId);
                List<Long> submissionIds = jdbc.queryForList(
                        "select id from jury_submissions where defence_id = ? order by id", Long.class, defenceId);
                for (int i = 0; i < submissionIds.size() && i < gradingTimes.size(); i++) {
                    jdbc.update("update jury_submissions set submitted_at = ?, created_at = ?, updated_at = ? where id = ?",
                            ts(gradingTimes.get(i)), ts(gradingTimes.get(i)), ts(gradingTimes.get(i)), submissionIds.get(i));
                }
                jdbc.update("""
                        update grades g set created_at = js.submitted_at, updated_at = js.submitted_at
                        from jury_submissions js
                        where js.defence_id = g.defence_id and js.jury_member_id = g.jury_member_id and g.defence_id = ?
                        """, defenceId);
                if (!gradingTimes.isEmpty()) {
                    Instant computed = gradingTimes.get(gradingTimes.size() - 1);
                    jdbc.update("update final_grades set computed_at = ?, created_at = ?, updated_at = ? where defence_id = ?",
                            ts(computed), ts(computed), ts(computed), defenceId);
                }
            }
        }
    }

    private static boolean isSpread(String action) {
        return !(action.equals("Submitted proposal") || action.equals("Resubmitted proposal") || action.equals("Started evaluation")
                || action.equals("Approved proposal") || action.equals("Rejected proposal") || action.equals("Requested changes")
                || action.startsWith("Assigned supervisor") || action.equals("Scheduled defence") || action.equals("Rescheduled defence")
                || action.equals("Closed defence session") || action.equals("Submitted jury scores")
                || action.startsWith("All jury members submitted") || action.equals("Closed project")
                || action.startsWith("Commented on ") || action.startsWith("Acknowledged "));
    }

    private static Timestamp ts(Instant instant) {
        return Timestamp.from(instant);
    }
}
