package pt.ua.juryflow.client.common;

import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.admin.model.AuditService;
import pt.ua.juryflow.client.admin.model.CriteriaService;
import pt.ua.juryflow.client.admin.model.EditionAdminService;
import pt.ua.juryflow.client.admin.model.ImportService;
import pt.ua.juryflow.client.admin.model.MilestoneService;
import pt.ua.juryflow.client.admin.model.UserAdminService;
import pt.ua.juryflow.client.auth.model.AuthService;
import pt.ua.juryflow.client.common.model.EditionService;
import pt.ua.juryflow.client.common.model.HealthService;
import pt.ua.juryflow.client.common.model.ProfessorService;
import pt.ua.juryflow.client.comparison.model.ComparisonService;
import pt.ua.juryflow.client.defence.model.DefenceService;
import pt.ua.juryflow.client.deliverable.model.DeliverableService;
import pt.ua.juryflow.client.grading.model.GradingService;
import pt.ua.juryflow.client.minutes.model.MinutesService;
import pt.ua.juryflow.client.project.model.ProjectService;

/** Every service of the client, built on one ApiClient. Controllers get them from here. */
public class AppServices {

    private final ApiClient api;
    private final AuthService auth;
    private final EditionService editions;
    private final ProfessorService professors;
    private final HealthService health;
    private final ProjectService projects;
    private final DeliverableService deliverables;
    private final DefenceService defences;
    private final GradingService grading;
    private final MinutesService minutes;
    private final ComparisonService comparison;
    private final EditionAdminService editionAdmin;
    private final MilestoneService milestones;
    private final CriteriaService criteria;
    private final UserAdminService users;
    private final ImportService imports;
    private final AuditService audit;

    public AppServices(ApiClient api) {
        this.api = api;
        this.auth = new AuthService(api);
        this.editions = new EditionService(api);
        this.professors = new ProfessorService(api);
        this.health = new HealthService(api);
        this.projects = new ProjectService(api);
        this.deliverables = new DeliverableService(api);
        this.defences = new DefenceService(api);
        this.grading = new GradingService(api);
        this.minutes = new MinutesService(api);
        this.comparison = new ComparisonService(api);
        this.editionAdmin = new EditionAdminService(api);
        this.milestones = new MilestoneService(api);
        this.criteria = new CriteriaService(api);
        this.users = new UserAdminService(api);
        this.imports = new ImportService(api);
        this.audit = new AuditService(api);
    }

    public ApiClient api() {
        return api;
    }

    public AuthService auth() {
        return auth;
    }

    public EditionService editions() {
        return editions;
    }

    public ProfessorService professors() {
        return professors;
    }

    public HealthService health() {
        return health;
    }

    public ProjectService projects() {
        return projects;
    }

    public DeliverableService deliverables() {
        return deliverables;
    }

    public DefenceService defences() {
        return defences;
    }

    public GradingService grading() {
        return grading;
    }

    public MinutesService minutes() {
        return minutes;
    }

    public ComparisonService comparison() {
        return comparison;
    }

    public EditionAdminService editionAdmin() {
        return editionAdmin;
    }

    public MilestoneService milestones() {
        return milestones;
    }

    public CriteriaService criteria() {
        return criteria;
    }

    public UserAdminService users() {
        return users;
    }

    public ImportService imports() {
        return imports;
    }

    public AuditService audit() {
        return audit;
    }
}
