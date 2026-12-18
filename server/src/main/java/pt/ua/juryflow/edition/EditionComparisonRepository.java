package pt.ua.juryflow.edition;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read-only aggregate queries for comparing the editions of a course. Each query covers all editions of the course
 * at once and groups by edition, so the number of queries does not depend on the number of editions.
 */
@Repository
public class EditionComparisonRepository {

    /** Upper bounds (exclusive) of the first three grade buckets; the last bucket is everything from 16.5. */
    static final String[] BUCKET_BOUNDS = {"9.5", "13.5", "16.5"};

    public record EditionRow(Long id, String academicYear) {
    }

    /** Proposals that received an approve or reject decision, how many were approved, and the mean time to approval. */
    public record Decisions(long decided, long approved, BigDecimal averageSecondsToApproval) {
    }

    /** Number of final grades, their mean and how many fall into each of the four buckets. */
    public record Grades(long count, BigDecimal average, long[] buckets) {
    }

    private final JdbcTemplate jdbc;

    public EditionComparisonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<EditionRow> editions(Long courseId) {
        return jdbc.query(
                "select id, academic_year from editions where course_id = ? order by academic_year, id",
                (rs, n) -> new EditionRow(rs.getLong("id"), rs.getString("academic_year")),
                courseId);
    }

    public Map<Long, Long> studentCounts(Long courseId) {
        Map<Long, Long> result = new LinkedHashMap<>();
        jdbc.query("""
                select es.edition_id, count(*) as n
                from edition_students es join editions e on e.id = es.edition_id
                where e.course_id = ?
                group by es.edition_id
                """, rs -> {
            result.put(rs.getLong("edition_id"), rs.getLong("n"));
        }, courseId);
        return result;
    }

    /** edition id to (state name to count); states without projects are absent. */
    public Map<Long, Map<String, Long>> projectCountsByState(Long courseId) {
        Map<Long, Map<String, Long>> result = new LinkedHashMap<>();
        jdbc.query("""
                select p.edition_id, p.state, count(*) as n
                from projects p join editions e on e.id = p.edition_id
                where e.course_id = ?
                group by p.edition_id, p.state
                """, rs -> {
            result.computeIfAbsent(rs.getLong("edition_id"), k -> new LinkedHashMap<>())
                    .put(rs.getString("state"), rs.getLong("n"));
        }, courseId);
        return result;
    }

    public Map<Long, Decisions> decisions(Long courseId) {
        Map<Long, Decisions> result = new LinkedHashMap<>();
        jdbc.query("""
                select p.edition_id,
                       count(*) as decided,
                       count(d.approved_at) as approved,
                       avg(greatest(extract(epoch from (d.approved_at - p.created_at)), 0)) filter (where d.approved_at is not null) as avg_seconds
                from projects p
                         join editions e on e.id = p.edition_id
                         join (select project_id, min(created_at) filter (where to_state = 'APPROVED') as approved_at
                               from project_events
                               where to_state in ('APPROVED', 'REJECTED')
                               group by project_id) d on d.project_id = p.id
                where e.course_id = ?
                group by p.edition_id
                """, rs -> {
            result.put(rs.getLong("edition_id"),
                    new Decisions(rs.getLong("decided"), rs.getLong("approved"), rs.getBigDecimal("avg_seconds")));
        }, courseId);
        return result;
    }

    public Map<Long, Grades> finalGrades(Long courseId) {
        Map<Long, Grades> result = new LinkedHashMap<>();
        jdbc.query("""
                select p.edition_id,
                       count(*) as n,
                       avg(fg.final_grade) as average,
                       count(*) filter (where fg.final_grade < %1$s) as b1,
                       count(*) filter (where fg.final_grade >= %1$s and fg.final_grade < %2$s) as b2,
                       count(*) filter (where fg.final_grade >= %2$s and fg.final_grade < %3$s) as b3,
                       count(*) filter (where fg.final_grade >= %3$s) as b4
                from final_grades fg
                         join projects p on p.id = fg.project_id
                         join editions e on e.id = p.edition_id
                where e.course_id = ?
                group by p.edition_id
                """.formatted((Object[]) BUCKET_BOUNDS), rs -> {
            long[] buckets = {rs.getLong("b1"), rs.getLong("b2"), rs.getLong("b3"), rs.getLong("b4")};
            result.put(rs.getLong("edition_id"), new Grades(rs.getLong("n"), rs.getBigDecimal("average"), buckets));
        }, courseId);
        return result;
    }
}
