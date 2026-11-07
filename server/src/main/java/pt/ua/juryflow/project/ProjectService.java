package pt.ua.juryflow.project;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.deliverable.DeliverableRepository;
import pt.ua.juryflow.defence.DefenceRepository;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionEnrolment;
import pt.ua.juryflow.edition.EditionEnrolmentRepository;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.project.dto.CandidateResponse;
import pt.ua.juryflow.project.dto.CreateProposalRequest;
import pt.ua.juryflow.project.dto.ProjectEventResponse;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.project.dto.ProposalRequest;
import pt.ua.juryflow.project.dto.SupervisedProjectResponse;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/** Proposals, project queries and history. */
@Service
public class ProjectService {

    static final List<WorkflowState> PENDING_STATES = List.of(WorkflowState.PROPOSED, WorkflowState.UNDER_EVALUATION);

    private final ProjectRepository projectRepository;
    private final ProjectEventRepository eventRepository;
    private final ProjectWorkflowService workflow;
    private final ProjectAccess access;
    private final EditionRepository editionRepository;
    private final EditionEnrolmentRepository enrolmentRepository;
    private final UserRepository userRepository;
    private final DeliverableRepository deliverableRepository;
    private final DefenceRepository defenceRepository;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectEventRepository eventRepository,
            ProjectWorkflowService workflow,
            ProjectAccess access,
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            UserRepository userRepository,
            DeliverableRepository deliverableRepository,
            DefenceRepository defenceRepository) {
        this.projectRepository = projectRepository;
        this.eventRepository = eventRepository;
        this.workflow = workflow;
        this.access = access;
        this.editionRepository = editionRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.userRepository = userRepository;
        this.deliverableRepository = deliverableRepository;
        this.defenceRepository = defenceRepository;
    }

    @Transactional
    public ProjectResponse createProposal(AuthenticatedUser caller, CreateProposalRequest request) {
        AccessGuard.requireStudent(caller);
        Edition edition = editionRepository.findById(request.editionId())
                .orElseThrow(() -> new NotFoundException("Edition not found"));
        Set<Long> memberIds = new LinkedHashSet<>();
        memberIds.add(caller.userId());
        memberIds.addAll(request.memberIds());
        if (projectRepository.findActiveStudentIds(edition.getId()).contains(caller.userId())) {
            throw new ConflictException("ALREADY_IN_PROJECT", "You already belong to a project in this edition");
        }
        List<User> students = validatedGroup(edition.getId(), memberIds, null);
        User author = students.stream().filter(s -> s.getId().equals(caller.userId())).findFirst().orElseThrow();

        Project project = projectRepository.save(
                Project.propose(edition, author, request.theme(), request.summary(), students));
        workflow.recordCreation(project, author, "Submitted proposal");
        return ProjectResponse.from(project);
    }

    @Transactional
    public ProjectResponse resubmitProposal(AuthenticatedUser caller, Long projectId, ProposalRequest request) {
        AccessGuard.requireStudent(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canEditProposal(access.relationsOf(caller, project)),
                "You are not a member of this project");
        ProjectWorkflow.requireTransition(project.getState(), WorkflowState.PROPOSED);

        List<User> students = validatedGroup(
                project.getEdition().getId(), new LinkedHashSet<>(request.memberIds()), project.getId());
        project.rewrite(request.theme(), request.summary(), students);
        User actor = userRepository.getReferenceById(caller.userId());
        workflow.transition(project, WorkflowState.PROPOSED, actor, "Resubmitted proposal", null);
        return ProjectResponse.from(project);
    }

    /** The caller's projects, newest first. A rejected one stays in the list as history. */
    @Transactional(readOnly = true)
    public List<ProjectResponse> listMine(AuthenticatedUser caller) {
        AccessGuard.requireStudent(caller);
        return projectRepository.findOfStudent(caller.userId()).stream().map(ProjectResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(AuthenticatedUser caller, Long projectId) {
        return ProjectResponse.from(readable(caller, projectId));
    }

    @Transactional(readOnly = true)
    public List<ProjectEventResponse> history(AuthenticatedUser caller, Long projectId) {
        Project project = readable(caller, projectId);
        return eventRepository.findHistory(project.getId()).stream().map(ProjectEventResponse::from).toList();
    }

    /** Professors: projects in the given states; without states, the proposals waiting for a decision. */
    @Transactional(readOnly = true)
    public List<ProjectResponse> listByStates(AuthenticatedUser caller, Collection<WorkflowState> states) {
        AccessGuard.requireProfessor(caller);
        Collection<WorkflowState> wanted = states == null || states.isEmpty() ? PENDING_STATES : states;
        return projectRepository.findByStateInOrderByUpdatedAtDescIdDesc(wanted).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    /** Professors: projects they supervise, with the number of deliverables waiting for them. */
    @Transactional(readOnly = true)
    public List<SupervisedProjectResponse> listSupervised(AuthenticatedUser caller) {
        AccessGuard.requireProfessor(caller);
        List<Project> projects = projectRepository.findBySupervisorIdOrderByUpdatedAtDescIdDesc(caller.userId());
        if (projects.isEmpty()) {
            return List.of();
        }
        List<Long> ids = projects.stream().map(Project::getId).toList();
        Map<Long, Integer> waiting = deliverableRepository.countAwaitingReviewByProject(ids).stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> ((Long) row[1]).intValue()));
        Set<Long> scheduled = new HashSet<>(defenceRepository.findScheduledProjectIds(ids));
        return projects.stream()
                .map(project -> new SupervisedProjectResponse(
                        ProjectResponse.from(project),
                        waiting.getOrDefault(project.getId(), 0),
                        project.getState() == WorkflowState.FINAL_SUBMITTED && !scheduled.contains(project.getId())))
                .toList();
    }

    /** Students of the edition who can still join a new group (plus the caller's own group after "changes requested"). */
    @Transactional(readOnly = true)
    public List<CandidateResponse> listCandidates(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireStudent(caller);
        if (!editionRepository.existsById(editionId)) {
            throw new NotFoundException("Edition not found");
        }
        List<EditionEnrolment> enrolments = enrolmentRepository.findByEditionIdWithStudent(editionId);
        AccessGuard.require(
                enrolments.stream().anyMatch(e -> e.getStudent().getId().equals(caller.userId())),
                "You are not enrolled in this edition");
        Set<Long> busy = new HashSet<>(projectRepository.findActiveStudentIds(editionId));
        projectRepository.findOfStudent(caller.userId()).stream()
                .filter(p -> p.getEdition().getId().equals(editionId) && p.getState() == WorkflowState.CHANGES_REQUESTED)
                .forEach(p -> p.getStudents().forEach(s -> busy.remove(s.getId())));
        return enrolments.stream()
                .map(EditionEnrolment::getStudent)
                .filter(User::isActive)
                .filter(student -> !busy.contains(student.getId()))
                .map(CandidateResponse::from)
                .toList();
    }

    private Project readable(AuthenticatedUser caller, Long projectId) {
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canView(access.relationsOf(caller, project)),
                "You are not a member of this project");
        return project;
    }

    /**
     * Checks a group: 2 to 5 distinct students, all enrolled in the edition and not bound to another project.
     * {@code ownProjectId} is the project being edited, whose members do not count as busy.
     */
    private List<User> validatedGroup(Long editionId, Set<Long> memberIds, Long ownProjectId) {
        if (memberIds.size() < Project.GROUP_MIN || memberIds.size() > Project.GROUP_MAX) {
            throw new ValidationFailedException(
                    "memberIds", "A group has " + Project.GROUP_MIN + " to " + Project.GROUP_MAX + " students");
        }
        Map<Long, User> users = userRepository.findByIdIn(memberIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Set<Long> enrolled = enrolmentRepository.findEnrolledStudentIds(editionId, memberIds);
        Set<Long> busy = new HashSet<>(ownProjectId == null
                ? projectRepository.findActiveStudentIds(editionId)
                : projectRepository.findActiveStudentIdsExcept(editionId, ownProjectId));

        List<User> students = new ArrayList<>();
        for (Long id : memberIds) {
            User user = users.get(id);
            if (user == null || user.getRole() != Role.STUDENT || !user.isActive()) {
                throw new ValidationFailedException("memberIds", "Every member must be a registered student");
            }
            if (!enrolled.contains(id)) {
                throw new ValidationFailedException("memberIds", user.getFullName() + " is not enrolled in this edition");
            }
            if (busy.contains(id)) {
                throw new ValidationFailedException("memberIds", user.getFullName() + " already belongs to another project");
            }
            students.add(user);
        }
        return students;
    }
}
