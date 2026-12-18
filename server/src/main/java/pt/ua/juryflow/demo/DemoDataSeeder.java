package pt.ua.juryflow.demo;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import pt.ua.juryflow.criterion.Criterion;
import pt.ua.juryflow.criterion.CriterionRepository;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.CourseRepository;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionEnrolment;
import pt.ua.juryflow.edition.EditionEnrolmentRepository;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.milestone.Milestone;
import pt.ua.juryflow.milestone.MilestoneRepository;
import pt.ua.juryflow.milestone.MilestoneType;
import pt.ua.juryflow.user.AdminBootstrap;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/**
 * Seeds one course with two editions for demos. Runs only with the "demo" profile and only once.
 * Every account gets the password from DEMO_PASSWORD; there is no default.
 * <ul>
 *   <li>2026/2027 (current): a project in every workflow state, see docs/demo-guide.md</li>
 *   <li>2025/2026 (finished): nine projects with a history (rejections, approvals spread over days, defences, grades),
 *       so that the edition comparison has something to compare</li>
 * </ul>
 * Everything is created through the real services; only the timestamps are moved into the past afterwards
 * ({@link DemoTimeline}).
 */
@Component
@Profile("demo")
@Order(AdminBootstrap.ORDER + 1)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String CURRENT_YEAR = "2026/2027";
    static final String PAST_YEAR = "2025/2026";

    private static final String[][] CURRENT_STUDENTS = {
        {"ana", "Ana Silva"}, {"bruno", "Bruno Santos"}, {"carla", "Carla Dias"}, {"diogo", "Diogo Pinto"},
        {"eva", "Eva Rocha"}, {"filipe", "Filipe Matos"}, {"gina", "Gina Lopes"}, {"hugo", "Hugo Faria"},
        {"iris", "Iris Moreira"}, {"joao", "João Teixeira"}, {"katia", "Kátia Nunes"}, {"luis", "Luís Barros"},
        {"marco", "Marco Ribeiro"}, {"nuno", "Nuno Cardoso"}, {"olga", "Olga Pereira"}, {"paulo", "Paulo Gomes"},
        {"rita", "Rita Carvalho"}, {"sara", "Sara Monteiro"}, {"tiago", "Tiago Azevedo"}, {"ursula", "Úrsula Freitas"},
    };
    private static final String[][] PAST_STUDENTS = {
        {"andre", "André Lopes"}, {"beatriz", "Beatriz Nogueira"}, {"claudio", "Cláudio Mota"},
        {"daniela", "Daniela Correia"}, {"emanuel", "Emanuel Reis"}, {"fabio", "Fábio Tavares"},
        {"graca", "Graça Vieira"}, {"henrique", "Henrique Sousa"}, {"ines", "Inês Machado"},
        {"jorge", "Jorge Ramos"}, {"laura", "Laura Fonseca"}, {"miguel", "Miguel Couto"}, {"nadia", "Nádia Pires"},
        {"oscar", "Óscar Henriques"}, {"patricia", "Patrícia Leal"}, {"ricardo", "Ricardo Neves"},
        {"simao", "Simão Duarte"}, {"telma", "Telma Bastos"}, {"vasco", "Vasco Esteves"}, {"xavier", "Xavier Cruz"},
    };

    private final DemoProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final EditionRepository editionRepository;
    private final EditionEnrolmentRepository enrolmentRepository;
    private final MilestoneRepository milestoneRepository;
    private final CriterionRepository criterionRepository;
    private final TransactionTemplate transaction;
    private final DemoProjectFlow flow;
    private final DemoTimeline timeline;

    public DemoDataSeeder(
            DemoProperties properties,
            PasswordEncoder passwordEncoder,
            UserRepository userRepository,
            CourseRepository courseRepository,
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            MilestoneRepository milestoneRepository,
            CriterionRepository criterionRepository,
            TransactionTemplate transaction,
            DemoProjectFlow flow,
            DemoTimeline timeline) {
        this.properties = properties;
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.editionRepository = editionRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.milestoneRepository = milestoneRepository;
        this.criterionRepository = criterionRepository;
        this.transaction = transaction;
        this.flow = flow;
        this.timeline = timeline;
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
        long[] editions = transaction.execute(status -> seedCatalogue());
        new DemoCurrentEdition(flow, timeline).seed(editions[0]);
        new DemoPastEdition(flow, timeline).seed(editions[1]);
        log.info("Seeded demo data: professors marta (admin), carlos, rui, sofia; 20 students in {} and 20 in {}",
                CURRENT_YEAR, PAST_YEAR);
    }

    /** Users, the course, both editions with milestones and criteria. Returns {current edition id, past edition id}. */
    private long[] seedCatalogue() {
        String hash = passwordEncoder.encode(properties.password());
        professor("marta", "Marta Costa", hash, true);
        professor("carlos", "Carlos Mendes", hash, false);
        professor("rui", "Rui Alves", hash, false);
        professor("sofia", "Sofia Lima", hash, false);

        Course course = courseRepository.save(new Course("PROJ", "Project course"));
        Edition current = editionRepository.save(new Edition(course, CURRENT_YEAR));
        Edition past = editionRepository.save(new Edition(course, PAST_YEAR));
        enrol(current, CURRENT_STUDENTS, 1, hash);
        enrol(past, PAST_STUDENTS, 101, hash);

        // The past edition gets its real (past) deadlines after its projects exist: the service refuses a final
        // submission after the deadline, so the history is built first and the dates are moved afterwards.
        milestones(current, "2027-03-01T23:59:00Z", "2027-05-25T23:59:00Z", "2027-05-31T23:59:00Z");
        milestones(past, "2027-03-01T23:59:00Z", "2027-05-25T23:59:00Z", "2027-05-31T23:59:00Z");
        criteria(current);
        criteria(past);
        return new long[] {current.getId(), past.getId()};
    }

    private void enrol(Edition edition, String[][] students, int firstNumber, String hash) {
        for (int i = 0; i < students.length; i++) {
            User student = userRepository.save(User.student(students[i][0], hash, students[i][1],
                    students[i][0] + "@students.example", String.format("%06d", firstNumber + i)));
            enrolmentRepository.save(new EditionEnrolment(edition, student));
        }
    }

    private void milestones(Edition edition, String first, String second, String last) {
        milestoneRepository.save(new Milestone(edition, "Milestone 1", "Architecture and first results",
                Instant.parse(first), 1, MilestoneType.INTERMEDIATE));
        milestoneRepository.save(new Milestone(edition, "Milestone 2", "Working prototype",
                Instant.parse(second), 2, MilestoneType.INTERMEDIATE));
        milestoneRepository.save(new Milestone(edition, "Final submission", "Report and source code",
                Instant.parse(last), 3, MilestoneType.FINAL));
    }

    private void criteria(Edition edition) {
        criterion(edition, "Report quality", "30", 1);
        criterion(edition, "Technical solution", "30", 2);
        criterion(edition, "Presentation", "20", 3);
        criterion(edition, "Answers to questions", "20", 4);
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

    // ---- shared by the two edition seeders ------------------------------------------------------

    static Instant daysAgo(int days) {
        return Instant.now().minus(Duration.ofDays(days));
    }

    static Instant at(LocalDate date, int hour) {
        return date.atTime(LocalTime.of(hour, 0)).toInstant(ZoneOffset.UTC);
    }

    /** The three professors who are not the supervisor. */
    static String[] juryWithout(String supervisor) {
        return Stream.of("marta", "carlos", "rui", "sofia").filter(p -> !p.equals(supervisor)).toArray(String[]::new);
    }

    static Map<String, Double> targets(Object... pairs) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], ((Number) pairs[i + 1]).doubleValue());
        }
        return map;
    }

    static List<String> list(String... values) {
        return List.of(values);
    }
}
