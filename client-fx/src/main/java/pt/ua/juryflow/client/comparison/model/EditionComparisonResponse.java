package pt.ua.juryflow.client.comparison.model;

import java.util.List;
import java.util.Map;

public record EditionComparisonResponse(
        Long editionId, String academicYear, long students, Projects projects, double approvalRate,
        Double averageDaysToApproval, Double averageFinalGrade, List<GradeBucket> gradeDistribution) {

    public record Projects(long total, Map<String, Long> byState) {
    }

    public record GradeBucket(String label, long count) {
    }
}
