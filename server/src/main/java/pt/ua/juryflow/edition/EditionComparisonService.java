package pt.ua.juryflow.edition;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.EditionComparisonRepository.Decisions;
import pt.ua.juryflow.edition.EditionComparisonRepository.EditionRow;
import pt.ua.juryflow.edition.EditionComparisonRepository.Grades;
import pt.ua.juryflow.edition.dto.EditionComparisonResponse;
import pt.ua.juryflow.edition.dto.EditionComparisonResponse.GradeBucket;
import pt.ua.juryflow.edition.dto.EditionComparisonResponse.Projects;
import pt.ua.juryflow.project.WorkflowState;

/**
 * Compares the editions of a course: size, project states, how many proposals were approved and how fast, and the
 * distribution of the final grades. Editions stay separate; the same measures are applied to each of them.
 */
@Service
public class EditionComparisonService {

    static final List<String> BUCKET_LABELS = List.of("0–9.4", "9.5–13.4", "13.5–16.4", "16.5–20");
    private static final BigDecimal SECONDS_PER_DAY = BigDecimal.valueOf(86_400);

    private final CourseRepository courseRepository;
    private final EditionComparisonRepository repository;

    public EditionComparisonService(CourseRepository courseRepository, EditionComparisonRepository repository) {
        this.courseRepository = courseRepository;
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<EditionComparisonResponse> compare(AuthenticatedUser caller, Long courseId) {
        AccessGuard.requireProfessor(caller);
        if (!courseRepository.existsById(courseId)) {
            throw new NotFoundException("Course not found");
        }
        List<EditionRow> editions = repository.editions(courseId);
        Map<Long, Long> students = repository.studentCounts(courseId);
        Map<Long, Map<String, Long>> states = repository.projectCountsByState(courseId);
        Map<Long, Decisions> decisions = repository.decisions(courseId);
        Map<Long, Grades> grades = repository.finalGrades(courseId);

        return editions.stream()
                .map(e -> build(e, students.getOrDefault(e.id(), 0L), states.get(e.id()), decisions.get(e.id()),
                        grades.get(e.id())))
                .toList();
    }

    static EditionComparisonResponse build(
            EditionRow edition, long students, Map<String, Long> stateCounts, Decisions decisions, Grades grades) {
        Map<String, Long> byState = new LinkedHashMap<>();
        long total = 0;
        for (WorkflowState state : WorkflowState.values()) {
            long count = stateCounts == null ? 0 : stateCounts.getOrDefault(state.name(), 0L);
            byState.put(state.name(), count);
            total += count;
        }

        double approvalRate = 0;
        Double daysToApproval = null;
        if (decisions != null && decisions.decided() > 0) {
            approvalRate = round((double) decisions.approved() / decisions.decided(), 4);
            if (decisions.approved() > 0 && decisions.averageSecondsToApproval() != null) {
                daysToApproval = decisions.averageSecondsToApproval()
                        .divide(SECONDS_PER_DAY, 2, RoundingMode.HALF_UP).doubleValue();
            }
        }

        Double averageGrade = null;
        long[] buckets = new long[BUCKET_LABELS.size()];
        if (grades != null && grades.count() > 0) {
            averageGrade = grades.average().setScale(2, RoundingMode.HALF_UP).doubleValue();
            buckets = grades.buckets();
        }
        List<GradeBucket> distribution = new ArrayList<>();
        for (int i = 0; i < BUCKET_LABELS.size(); i++) {
            distribution.add(new GradeBucket(BUCKET_LABELS.get(i), buckets[i]));
        }

        return new EditionComparisonResponse(edition.id(), edition.academicYear(), students,
                new Projects(total, byState), approvalRate, daysToApproval, averageGrade, distribution);
    }

    private static double round(double value, int places) {
        return BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).doubleValue();
    }
}
