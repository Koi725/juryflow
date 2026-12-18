package pt.ua.juryflow.demo;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.criterion.Criterion;
import pt.ua.juryflow.criterion.CriterionRepository;
import pt.ua.juryflow.defence.DefenceService;
import pt.ua.juryflow.defence.ParticipantRole;
import pt.ua.juryflow.defence.dto.ScheduleDefenceRequest;
import pt.ua.juryflow.defence.dto.SessionRequest;
import pt.ua.juryflow.deliverable.DeliverableService;
import pt.ua.juryflow.deliverable.UploadedFile;
import pt.ua.juryflow.deliverable.dto.SubmissionResponse;
import pt.ua.juryflow.grading.GradingService;
import pt.ua.juryflow.milestone.MilestoneRepository;
import pt.ua.juryflow.minutes.MinutesService;
import pt.ua.juryflow.project.ProjectService;
import pt.ua.juryflow.project.ProposalReviewService;
import pt.ua.juryflow.project.dto.CreateProposalRequest;
import pt.ua.juryflow.project.dto.DecisionRequest;
import pt.ua.juryflow.project.dto.ProposalDecisionKind;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/**
 * The demo data goes through the real services, one workflow step at a time, so every rule of the domain is applied.
 * Only the timestamps are changed afterwards, by {@link DemoTimeline}.
 */
@Component
@Profile("demo")
public class DemoProjectFlow {

    /** Per criterion offsets that cancel out in the weighted mean (weights 30, 30, 20, 20), to make the sheets look real. */
    private static final double[] CRITERION_OFFSET = {1.0, -1.0, 0.0, 0.0};
    private static final double[] JURY_OFFSET = {0.3, -0.3, 0.0};

    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final ProposalReviewService reviewService;
    private final DeliverableService deliverableService;
    private final DefenceService defenceService;
    private final GradingService gradingService;
    private final MinutesService minutesService;
    private final MilestoneRepository milestoneRepository;
    private final CriterionRepository criterionRepository;

    public DemoProjectFlow(
            UserRepository userRepository,
            ProjectService projectService,
            ProposalReviewService reviewService,
            DeliverableService deliverableService,
            DefenceService defenceService,
            GradingService gradingService,
            MinutesService minutesService,
            MilestoneRepository milestoneRepository,
            CriterionRepository criterionRepository) {
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.reviewService = reviewService;
        this.deliverableService = deliverableService;
        this.defenceService = defenceService;
        this.gradingService = gradingService;
        this.minutesService = minutesService;
        this.milestoneRepository = milestoneRepository;
        this.criterionRepository = criterionRepository;
    }

    // ---- proposal and decision -------------------------------------------------------------------

    /** The author submits a proposal for the group (the author is a member too). */
    public long propose(Long editionId, String theme, String summary, String author, String... others) {
        List<Long> memberIds = new ArrayList<>();
        for (String other : others) {
            memberIds.add(id(other));
        }
        return projectService.createProposal(caller(author), new CreateProposalRequest(editionId, theme, summary, memberIds)).id();
    }

    public void startEvaluation(long projectId) {
        reviewService.startEvaluation(caller("marta"), projectId);
    }

    public void approve(long projectId, String supervisor, String comment) {
        reviewService.startEvaluation(caller("marta"), projectId);
        reviewService.decide(caller("marta"), projectId,
                new DecisionRequest(ProposalDecisionKind.APPROVE, comment, id(supervisor)));
    }

    public void reject(long projectId, String comment) {
        reviewService.startEvaluation(caller("marta"), projectId);
        reviewService.decide(caller("marta"), projectId, new DecisionRequest(ProposalDecisionKind.REJECT, comment, null));
    }

    public void requestChanges(long projectId, String comment) {
        reviewService.startEvaluation(caller("marta"), projectId);
        reviewService.decide(caller("marta"), projectId,
                new DecisionRequest(ProposalDecisionKind.REQUEST_CHANGES, comment, null));
    }

    // ---- deliverables ------------------------------------------------------------------------------

    /** A student submits the deliverable of the milestone at {@code position} (1 based). Returns the submission id. */
    public long submit(long projectId, String student, long editionId, int position, String notes) {
        long milestoneId = milestoneRepository.findByEditionIdOrderByPositionAscIdAsc(editionId).get(position - 1).getId();
        String fileName = position == 3 ? "final-report.pdf" : "milestone-" + position + ".pdf";
        SubmissionResponse submission = deliverableService.submit(
                caller(student), projectId, milestoneId, notes, new UploadedFile(fileName, samplePdf()));
        return submission.id();
    }

    public void comment(String supervisor, long submissionId, String text) {
        deliverableService.comment(caller(supervisor), submissionId, text);
    }

    public void acknowledge(String supervisor, long submissionId) {
        deliverableService.acknowledge(caller(supervisor), submissionId);
    }

    // ---- defence, session, grading, closing --------------------------------------------------------

    /** The supervisor schedules the defence {@code daysAhead} days from today (the service only accepts the future). */
    public void scheduleDefence(long projectId, String supervisor, int daysAhead, String time, String room, String... jury) {
        List<Long> juryIds = new ArrayList<>();
        for (String member : jury) {
            juryIds.add(id(member));
        }
        String date = LocalDate.now(java.time.ZoneOffset.UTC).plusDays(daysAhead).toString();
        defenceService.schedule(caller(supervisor), projectId, new ScheduleDefenceRequest(date, time, room, 40, juryIds));
    }

    /** A jury member records and closes the session: everybody present, two time lines, a note per student. */
    public void closeSession(long projectId, String juryMember, String supervisor, List<String> students, List<String> jury) {
        List<SessionRequest.Attendance> attendance = new ArrayList<>();
        List<SessionRequest.Behaviour> behaviour = new ArrayList<>();
        for (String student : students) {
            attendance.add(new SessionRequest.Attendance(id(student), ParticipantRole.STUDENT, true));
            behaviour.add(new SessionRequest.Behaviour(id(student), "Clear answers and good teamwork."));
        }
        for (String member : jury) {
            attendance.add(new SessionRequest.Attendance(id(member), ParticipantRole.JURY, true));
        }
        attendance.add(new SessionRequest.Attendance(id(supervisor), ParticipantRole.SUPERVISOR, true));
        List<SessionRequest.Time> times = List.of(
                new SessionRequest.Time("Presentation", 15, 14),
                new SessionRequest.Time("Questions from the jury", 20, 22));
        defenceService.closeSession(caller(juryMember), projectId, new SessionRequest(attendance, times, behaviour));
    }

    /**
     * Every jury member submits a complete sheet. {@code targets} maps each student's username to the final grade the
     * sheets should give: all criteria are scored around it with offsets that cancel in the weighted mean.
     * The last submission moves the project to GRADED.
     */
    public void grade(long projectId, long editionId, Map<String, Double> targets, String... jury) {
        List<Criterion> criteria = criterionRepository.findByEditionIdOrderByPositionAscIdAsc(editionId);
        for (int j = 0; j < jury.length; j++) {
            Map<Long, Map<Long, BigDecimal>> scores = new LinkedHashMap<>();
            for (Map.Entry<String, Double> target : targets.entrySet()) {
                Map<Long, BigDecimal> row = new LinkedHashMap<>();
                for (int c = 0; c < criteria.size(); c++) {
                    double value = target.getValue() + CRITERION_OFFSET[c % CRITERION_OFFSET.length] + JURY_OFFSET[j % JURY_OFFSET.length];
                    row.put(criteria.get(c).getId(), BigDecimal.valueOf(Math.round(value * 100) / 100.0).setScale(2));
                }
                scores.put(id(target.getKey()), row);
            }
            gradingService.submitScores(caller(jury[j]), projectId, scores);
        }
    }

    public void closeProject(long projectId, String juryMember) {
        minutesService.closeProject(caller(juryMember), projectId);
    }

    // ---- helpers -----------------------------------------------------------------------------------

    private AuthenticatedUser caller(String username) {
        User user = userRepository.findByUsername(username).orElseThrow();
        return new AuthenticatedUser(user.getId(), user.getUsername(), user.getRole(), user.isAdmin(), null);
    }

    private Long id(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    private static byte[] samplePdf() {
        return "%PDF-1.4\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n"
                .getBytes(StandardCharsets.US_ASCII);
    }
}
