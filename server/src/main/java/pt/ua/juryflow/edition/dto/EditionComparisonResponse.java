package pt.ua.juryflow.edition.dto;

import java.util.List;
import java.util.Map;

/** One edition of a course, with the figures used to compare editions. */
public record EditionComparisonResponse(
        Long editionId,
        String academicYear,
        long students,
        Projects projects,
        double approvalRate,
        Double averageDaysToApproval,
        Double averageFinalGrade,
        List<GradeBucket> gradeDistribution) {

    /** {@code byState} has an entry for every workflow state, zero included. */
    public record Projects(long total, Map<String, Long> byState) {
    }

    public record GradeBucket(String label, long count) {
    }
}
