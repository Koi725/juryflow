package pt.ua.juryflow.demo;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.criterion.Criterion;
import pt.ua.juryflow.criterion.CriterionRepository;
import pt.ua.juryflow.deliverable.DeliverableService;
import pt.ua.juryflow.deliverable.UploadedFile;
import pt.ua.juryflow.deliverable.dto.SubmissionResponse;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.CourseRepository;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionEnrolment;
import pt.ua.juryflow.edition.EditionEnrolmentRepository;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.milestone.Milestone;
import pt.ua.juryflow.milestone.MilestoneRepository;
import pt.ua.juryflow.milestone.MilestoneType;
import pt.ua.juryflow.project.ProjectService;
import pt.ua.juryflow.project.ProposalReviewService;
import pt.ua.juryflow.project.dto.CreateProposalRequest;
import pt.ua.juryflow.project.dto.DecisionRequest;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.project.dto.ProposalDecisionKind;
import pt.ua.juryflow.user.AdminBootstrap;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/**
 * Seeds a small course for demos: professors, students, an edition with milestones and criteria, and three projects
 * at different points of the workflow. Runs only with the "demo" profile and only once.
 * Every account gets the password from DEMO_PASSWORD; there is no default.
 */
@Component
@Profile("demo")
@Order(AdminBootstrap.ORDER + 1)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String ACADEMIC_YEAR = "2026/2027";

    private final DemoProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final EditionRepository editionRepository;
    private final EditionEnrolmentRepository enrolmentRepository;
    private final MilestoneRepository milestoneRepository;
    private final CriterionRepository criterionRepository;
    private final ProjectService projectService;
    private final ProposalReviewService reviewService;
    private final DeliverableService deliverableService;
    private final TransactionTemplate transaction;

    public DemoDataSeeder(
            DemoProperties properties,
            PasswordEncoder passwordEncoder,
            UserRepository userRepository,
            CourseRepository courseRepository,
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            MilestoneRepository milestoneRepository,
            CriterionRepository criterionRepository,
            ProjectService projectService,
            ProposalReviewService reviewService,
            DeliverableService deliverableService,
            TransactionTemplate transaction) {
        this.properties = properties;
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.editionRepository = editionRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.milestoneRepository = milestoneRepository;
        this.criterionRepository = criterionRepository;
        this.projectService = projectService;
        this.reviewService = reviewService;
        this.deliverableService = deliverableService;
        this.transaction = transaction;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.password().length() < 8) {
            throw new IllegalStateException("The demo profile needs DEMO_PASSWORD with at least 8 characters");
        }
        if (userRepository.existsByUsername("marta")) {
            log.info("Demo data already present, nothing to seed");
            return;
        }
        Long editionId = transaction.execute(status -> seedCatalogue());
        seedProjects(editionId);
        log.info("Seeded demo data: accounts marta (admin), carlos, rui, sofia, ana, bruno, carla, diogo, eva, filipe");
    }

    private Long seedCatalogue() {
        String hash = passwordEncoder.encode(properties.password());
        professor("marta", "Marta Costa", hash, true);
        professor("carlos", "Carlos Mendes", hash, false);
        professor("rui", "Rui Alves", hash, false);
        professor("sofia", "Sofia Lima", hash, false);

        Course course = courseRepository.save(new Course("PROJ", "Project course"));
        Edition edition = editionRepository.save(new Edition(course, ACADEMIC_YEAR));
        String[][] students = {
            {"ana", "Ana Silva"}, {"bruno", "Bruno Santos"}, {"carla", "Carla Dias"}, {"diogo", "Diogo Pinto"},
            {"eva", "Eva Rocha"}, {"filipe", "Filipe Matos"}, {"gina", "Gina Lopes"}, {"hugo", "Hugo Faria"},
        };
        for (int i = 0; i < students.length; i++) {
            User student = userRepository.save(User.student(
                    students[i][0], hash, students[i][1], students[i][0] + "@students.example", String.format("%06d", i + 1)));
            enrolmentRepository.save(new EditionEnrolment(edition, student));
        }

        milestoneRepository.save(new Milestone(edition, "Milestone 1", "Architecture and first results",
                Instant.parse("2027-03-01T23:59:00Z"), 1, MilestoneType.INTERMEDIATE));
        milestoneRepository.save(new Milestone(edition, "Milestone 2", "Working prototype",
                Instant.parse("2027-05-25T23:59:00Z"), 2, MilestoneType.INTERMEDIATE));
        milestoneRepository.save(new Milestone(edition, "Final submission", "Report and source code",
                Instant.parse("2027-05-31T23:59:00Z"), 3, MilestoneType.FINAL));

        criterion(edition, "Report quality", "30", 1);
        criterion(edition, "Technical solution", "30", 2);
        criterion(edition, "Presentation", "20", 3);
        criterion(edition, "Answers to questions", "20", 4);
        return edition.getId();
    }

    private void seedProjects(Long editionId) {
        AuthenticatedUser marta = caller("marta");
        AuthenticatedUser carlos = caller("carlos");
        AuthenticatedUser ana = caller("ana");

        // In progress: approved, supervised by Carlos, first milestone submitted and commented.
        ProjectResponse occupancy = projectService.createProposal(ana, new CreateProposalRequest(
                editionId, "Smart campus occupancy monitor",
                "Sensors and a dashboard that show how full each study room is, to help students find a free space.",
                java.util.List.of(id("carla"), id("diogo"))));
        reviewService.startEvaluation(marta, occupancy.id());
        reviewService.decide(marta, occupancy.id(),
                new DecisionRequest(ProposalDecisionKind.APPROVE, "Good scope for the semester.", id("carlos")));
        long milestoneOne = milestoneRepository.findByEditionIdOrderByPositionAscIdAsc(editionId).get(0).getId();
        SubmissionResponse submission = deliverableService.submit(
                ana, occupancy.id(), milestoneOne, "First version of the architecture and the sensor choice.",
                new UploadedFile("milestone-1.pdf", samplePdf()));
        deliverableService.comment(carlos, submission.id(), "Please detail the data model.");

        // Waiting for a decision.
        projectService.createProposal(caller("bruno"), new CreateProposalRequest(
                editionId, "Library seat booking app",
                "A mobile-friendly web app to reserve seats in the library with check-in by QR code and automatic release.",
                java.util.List.of(id("eva"))));

        // Under evaluation.
        ProjectResponse wellbeing = projectService.createProposal(caller("filipe"), new CreateProposalRequest(
                editionId, "Student wellbeing check-in",
                "Anonymous weekly check-in form for students with aggregated reports for the course coordination.",
                java.util.List.of(id("gina"))));
        reviewService.startEvaluation(marta, wellbeing.id());
    }

    private void professor(String username, String fullName, String hash, boolean admin) {
        String email = username + "@university.example";
        userRepository.save(admin
                ? User.adminProfessor(username, hash, fullName, email)
                : User.professor(username, hash, fullName, email));
    }

    private void criterion(Edition edition, String name, String weight, int position) {
        criterionRepository.save(new Criterion(
                edition, name, new BigDecimal(weight), BigDecimal.ZERO, new BigDecimal("20"), position));
    }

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
