package pt.ua.juryflow.grading;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.criterion.Criterion;
import pt.ua.juryflow.criterion.CriterionRepository;
import pt.ua.juryflow.criterion.CriterionService;
import pt.ua.juryflow.defence.Defence;
import pt.ua.juryflow.defence.DefenceRepository;
import pt.ua.juryflow.grading.GradeCalculator.CriterionSpec;
import pt.ua.juryflow.grading.GradeCalculator.Scale;
import pt.ua.juryflow.grading.dto.CriterionSummaryResponse;
import pt.ua.juryflow.grading.dto.FinalGradeResponse;
import pt.ua.juryflow.grading.dto.GradingCriterionResponse;
import pt.ua.juryflow.grading.dto.GradingSheetResponse;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.ProjectAccess;
import pt.ua.juryflow.project.ProjectPolicy;
import pt.ua.juryflow.project.ProjectWorkflowService;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;
import pt.ua.juryflow.user.dto.PersonRef;

/**
 * Jury grading. Each jury member scores every student on every criterion; when the last member submits, the project
 * becomes GRADED and an immutable snapshot of the final grades is stored.
 */
@Service
public class GradingService {

    private final ProjectAccess access;
    private final ProjectWorkflowService workflow;
    private final DefenceRepository defenceRepository;
    private final CriterionRepository criterionRepository;
    private final GradeRepository gradeRepository;
    private final JurySubmissionRepository submissionRepository;
    private final FinalGradeRepository finalGradeRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final Scale outputScale;

    public GradingService(
            ProjectAccess access,
            ProjectWorkflowService workflow,
            DefenceRepository defenceRepository,
            CriterionRepository criterionRepository,
            GradeRepository gradeRepository,
            JurySubmissionRepository submissionRepository,
            FinalGradeRepository finalGradeRepository,
            UserRepository userRepository,
            Clock clock,
            @Value("${juryflow.grading.scale-min:0}") BigDecimal scaleMin,
            @Value("${juryflow.grading.scale-max:20}") BigDecimal scaleMax) {
        this.access = access;
        this.workflow = workflow;
        this.defenceRepository = defenceRepository;
        this.criterionRepository = criterionRepository;
        this.gradeRepository = gradeRepository;
        this.submissionRepository = submissionRepository;
        this.finalGradeRepository = finalGradeRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.outputScale = new Scale(scaleMin, scaleMax);
    }

    public Scale scale() {
        return outputScale;
    }

    @Transactional(readOnly = true)
    public GradingSheetResponse getSheet(AuthenticatedUser caller, Long projectId) {
        Context context = readableContext(caller, projectId);
        Project project = context.project();
        Map<Long, Map<Long, Map<Long, BigDecimal>>> byMember = scoresByMember(context.defence().getId());
        Set<Long> submitted = submittedMembers(context.defence().getId());

        List<GradingSheetResponse.MemberScores> members = new ArrayList<>();
        for (User member : context.defence().getJury()) {
            boolean done = submitted.contains(member.getId());
            boolean visible = done || member.getId().equals(caller.userId());
            members.add(new GradingSheetResponse.MemberScores(
                    PersonRef.from(member), done, visible ? byMember.getOrDefault(member.getId(), Map.of()) : null));
        }
        return new GradingSheetResponse(
                project.getId(),
                project.getTheme(),
                project.getState(),
                context.criteria().stream().map(GradingCriterionResponse::from).toList(),
                new GradingSheetResponse.Scale(outputScale.min(), outputScale.max()),
                project.getStudents().stream().map(PersonRef::from).toList(),
                members,
                caller.userId(),
                !members.isEmpty() && members.stream().allMatch(GradingSheetResponse.MemberScores::submitted));
    }

    @Transactional
    public GradingSheetResponse saveScores(AuthenticatedUser caller, Long projectId, Map<Long, Map<Long, BigDecimal>> scores) {
        write(caller, projectId, scores, false);
        return getSheet(caller, projectId);
    }

    @Transactional
    public GradingSheetResponse submitScores(AuthenticatedUser caller, Long projectId, Map<Long, Map<Long, BigDecimal>> scores) {
        write(caller, projectId, scores, true);
        return getSheet(caller, projectId);
    }

    /**
     * Final grades per student. Once the project is GRADED they come from the stored snapshot; before that they are
     * computed from the sheets the caller may see (submitted ones and the caller's own).
     */
    @Transactional(readOnly = true)
    public List<FinalGradeResponse> getFinalGrades(AuthenticatedUser caller, Long projectId) {
        Context context = readableContext(caller, projectId);
        Set<Long> visible = new HashSet<>(submittedMembers(context.defence().getId()));
        visible.add(caller.userId());
        return finals(context.project(), context.defence(), context.criteria(), visible);
    }

    /** Used by the minutes: snapshot when graded, otherwise what the submitted sheets give so far. */
    @Transactional(readOnly = true)
    public List<FinalGradeResponse> finalsForMinutes(Project project, Defence defence) {
        List<Criterion> criteria = criterionRepository.findByEditionIdOrderByPositionAscIdAsc(project.getEdition().getId());
        return finals(project, defence, criteria, submittedMembers(defence.getId()));
    }

    /** Average raw score per criterion and student over the jury members who submitted. */
    @Transactional(readOnly = true)
    public List<CriterionSummaryResponse> criterionSummary(Project project, Defence defence) {
        List<Criterion> criteria = criterionRepository.findByEditionIdOrderByPositionAscIdAsc(project.getEdition().getId());
        Set<Long> submitted = submittedMembers(defence.getId());
        List<Grade> grades = gradeRepository.findByDefenceId(defence.getId()).stream()
                .filter(g -> submitted.contains(g.getJuryMemberId())).toList();
        List<CriterionSummaryResponse> result = new ArrayList<>();
        for (Criterion criterion : criteria) {
            List<CriterionSummaryResponse.StudentAverage> averages = new ArrayList<>();
            for (User student : project.getStudents()) {
                List<BigDecimal> scores = grades.stream()
                        .filter(g -> g.getCriterionId().equals(criterion.getId()) && g.getStudentId().equals(student.getId()))
                        .map(Grade::getScore).toList();
                BigDecimal average = scores.isEmpty() ? null : GradeCalculator.round(
                        scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                                .divide(BigDecimal.valueOf(scores.size()), MathContext.DECIMAL64));
                averages.add(new CriterionSummaryResponse.StudentAverage(PersonRef.from(student), average));
            }
            result.add(new CriterionSummaryResponse(
                    criterion.getId(), criterion.getName(), criterion.getWeight(), criterion.getScaleMin(),
                    criterion.getScaleMax(), averages));
        }
        return result;
    }

    // ---- internals ------------------------------------------------------------------------------

    private record Context(Project project, Defence defence, List<Criterion> criteria) {
    }

    private Context readableContext(AuthenticatedUser caller, Long projectId) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canReadDefenceRecord(access.relationsOf(caller, project)),
                "Only the jury, the supervisor or an administrator can see the grading sheet");
        return contextOf(project);
    }

    private Context contextOf(Project project) {
        if (!project.getState().hasDefenceTakenPlace()) {
            throw new ConflictException("DEFENCE_NOT_HELD", "The defence did not take place yet");
        }
        Defence defence = defenceRepository.findByProjectId(project.getId())
                .orElseThrow(() -> new ConflictException("DEFENCE_NOT_SCHEDULED", "The defence is not scheduled yet"));
        return new Context(project, defence,
                criterionRepository.findByEditionIdOrderByPositionAscIdAsc(project.getEdition().getId()));
    }

    private void write(AuthenticatedUser caller, Long projectId, Map<Long, Map<Long, BigDecimal>> scores, boolean submit) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canGrade(access.relationsOf(caller, project)), "Only jury members can grade");
        Context context = contextOf(project);
        Defence defence = defenceRepository.lockById(context.defence().getId()).orElseThrow();

        if (project.getState() != WorkflowState.DEFENDED) {
            throw new ConflictException("GRADING_NOT_OPEN", "Grading is not open for this project");
        }
        if (submissionRepository.existsByDefenceIdAndJuryMemberId(defence.getId(), caller.userId())) {
            throw new ConflictException("ALREADY_SUBMITTED", "You already submitted your scores");
        }
        List<Criterion> criteria = context.criteria();
        BigDecimal totalWeight = criteria.stream().map(Criterion::getWeight).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (criteria.isEmpty() || totalWeight.compareTo(CriterionService.FULL_WEIGHT) != 0) {
            throw new ConflictException("CRITERIA_INCOMPLETE",
                    "Grading needs the edition's criteria to be complete: weights must add up to 100");
        }

        Map<Long, Map<Long, BigDecimal>> clean = validatedScores(project, criteria, scores, submit);
        gradeRepository.deleteByDefenceIdAndJuryMemberId(defence.getId(), caller.userId());
        gradeRepository.flush();
        clean.forEach((studentId, row) -> row.forEach((criterionId, score) ->
                gradeRepository.save(new Grade(defence.getId(), caller.userId(), studentId, criterionId, score))));
        if (!submit) {
            return;
        }

        User actor = userRepository.getReferenceById(caller.userId());
        submissionRepository.save(new JurySubmission(defence.getId(), caller.userId(), clock.instant()));
        Set<Long> submitted = submittedMembers(defence.getId());
        boolean everyone = defence.getJury().stream().allMatch(member -> submitted.contains(member.getId()));
        if (everyone) {
            storeSnapshot(project, defence, criteria);
            workflow.transition(project, WorkflowState.GRADED, actor, "All jury members submitted their scores", null);
        } else {
            workflow.recordAction(project, actor, "Submitted jury scores", null);
        }
    }

    /** Scores must belong to the project's students and the edition's criteria and lie inside each criterion's scale. */
    private Map<Long, Map<Long, BigDecimal>> validatedScores(
            Project project, List<Criterion> criteria, Map<Long, Map<Long, BigDecimal>> scores, boolean requireComplete) {
        Map<Long, Criterion> byId = criteria.stream().collect(Collectors.toMap(Criterion::getId, c -> c));
        Set<Long> studentIds = project.getStudents().stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, Map<Long, BigDecimal>> clean = new LinkedHashMap<>();
        List<pt.ua.juryflow.common.error.ApiError.FieldViolation> problems = new ArrayList<>();

        scores.forEach((studentId, row) -> {
            if (!studentIds.contains(studentId)) {
                problems.add(violation("scores." + studentId, "Not a student of this project"));
                return;
            }
            if (row == null) {
                return;
            }
            row.forEach((criterionId, score) -> {
                Criterion criterion = byId.get(criterionId);
                String key = studentId + "-" + criterionId;
                if (criterion == null) {
                    problems.add(violation(key, "Not a criterion of this edition"));
                } else if (score != null) {
                    if (score.compareTo(criterion.getScaleMin()) < 0 || score.compareTo(criterion.getScaleMax()) > 0) {
                        problems.add(violation(key, "Between " + criterion.getScaleMin().stripTrailingZeros().toPlainString()
                                + " and " + criterion.getScaleMax().stripTrailingZeros().toPlainString()));
                    } else if (score.stripTrailingZeros().scale() > 2) {
                        problems.add(violation(key, "At most two decimals"));
                    } else {
                        clean.computeIfAbsent(studentId, id -> new HashMap<>()).put(criterionId, score);
                    }
                }
            });
        });
        if (requireComplete) {
            for (Long studentId : studentIds) {
                for (Criterion criterion : criteria) {
                    if (!clean.getOrDefault(studentId, Map.of()).containsKey(criterion.getId())) {
                        problems.add(violation(studentId + "-" + criterion.getId(), "Required"));
                    }
                }
            }
        }
        if (!problems.isEmpty()) {
            throw new ValidationFailedException(problems);
        }
        return clean;
    }

    private static pt.ua.juryflow.common.error.ApiError.FieldViolation violation(String field, String message) {
        return new pt.ua.juryflow.common.error.ApiError.FieldViolation(field, message);
    }

    private void storeSnapshot(Project project, Defence defence, List<Criterion> criteria) {
        Map<Long, Map<Long, Map<Long, BigDecimal>>> byMember = scoresByMember(defence.getId());
        List<CriterionSpec> specs = specsOf(criteria);
        for (User student : project.getStudents()) {
            Map<Long, BigDecimal> memberGrades = new LinkedHashMap<>();
            List<BigDecimal> raw = new ArrayList<>();
            for (User member : defence.getJury()) {
                BigDecimal grade = GradeCalculator.memberGrade(
                        specs, byMember.getOrDefault(member.getId(), Map.of()).get(student.getId()), outputScale);
                raw.add(grade);
                memberGrades.put(member.getId(), GradeCalculator.round(grade));
            }
            BigDecimal finalGrade = GradeCalculator.round(GradeCalculator.finalGrade(raw));
            finalGradeRepository.save(new FinalGrade(
                    project.getId(), defence.getId(), student.getId(), finalGrade, memberGrades, clock.instant()));
        }
    }

    private List<FinalGradeResponse> finals(Project project, Defence defence, List<Criterion> criteria, Set<Long> visibleMembers) {
        if (project.getState() == WorkflowState.GRADED || project.getState() == WorkflowState.CLOSED) {
            Map<Long, FinalGrade> snapshot = finalGradeRepository.findByProjectId(project.getId()).stream()
                    .collect(Collectors.toMap(FinalGrade::getStudentId, f -> f));
            return project.getStudents().stream().map(student -> {
                FinalGrade stored = snapshot.get(student.getId());
                List<BigDecimal> members = defence.getJury().stream()
                        .map(member -> stored == null ? null : stored.getMemberGrades().get(member.getId())).toList();
                return new FinalGradeResponse(PersonRef.from(student), members, stored == null ? null : stored.getFinalGrade());
            }).toList();
        }
        Map<Long, Map<Long, Map<Long, BigDecimal>>> byMember = scoresByMember(defence.getId());
        List<CriterionSpec> specs = specsOf(criteria);
        return project.getStudents().stream().map(student -> {
            List<BigDecimal> raw = defence.getJury().stream()
                    .map(member -> visibleMembers.contains(member.getId())
                            ? GradeCalculator.memberGrade(specs, byMember.getOrDefault(member.getId(), Map.of()).get(student.getId()), outputScale)
                            : null)
                    .toList();
            return new FinalGradeResponse(
                    PersonRef.from(student),
                    raw.stream().map(GradeCalculator::round).toList(),
                    GradeCalculator.round(GradeCalculator.finalGrade(raw)));
        }).toList();
    }

    private static List<CriterionSpec> specsOf(List<Criterion> criteria) {
        return criteria.stream()
                .map(c -> new CriterionSpec(c.getId(), c.getWeight(), c.getScaleMin(), c.getScaleMax()))
                .toList();
    }

    private Map<Long, Map<Long, Map<Long, BigDecimal>>> scoresByMember(Long defenceId) {
        Map<Long, Map<Long, Map<Long, BigDecimal>>> result = new HashMap<>();
        for (Grade grade : gradeRepository.findByDefenceId(defenceId)) {
            result.computeIfAbsent(grade.getJuryMemberId(), id -> new HashMap<>())
                    .computeIfAbsent(grade.getStudentId(), id -> new HashMap<>())
                    .put(grade.getCriterionId(), grade.getScore());
        }
        return result;
    }

    private Set<Long> submittedMembers(Long defenceId) {
        return submissionRepository.findByDefenceId(defenceId).stream()
                .map(JurySubmission::getJuryMemberId).collect(Collectors.toSet());
    }
}
