package pt.ua.juryflow.deliverable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.common.error.PayloadTooLargeException;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.deliverable.dto.CommentResponse;
import pt.ua.juryflow.deliverable.dto.DeliverableRowResponse;
import pt.ua.juryflow.deliverable.dto.ReviewItemResponse;
import pt.ua.juryflow.deliverable.dto.SubmissionResponse;
import pt.ua.juryflow.deliverable.dto.SubmissionStatus;
import pt.ua.juryflow.milestone.Milestone;
import pt.ua.juryflow.milestone.MilestoneRepository;
import pt.ua.juryflow.milestone.dto.MilestoneResponse;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.ProjectAccess;
import pt.ua.juryflow.project.ProjectPolicy;
import pt.ua.juryflow.project.ProjectRelations;
import pt.ua.juryflow.project.ProjectRepository;
import pt.ua.juryflow.project.ProjectWorkflowService;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;
import pt.ua.juryflow.user.dto.PersonRef;

/** Submitting, replacing, downloading and reviewing deliverables. Replacing a file adds a new version. */
@Service
public class DeliverableService {

    static final Set<String> EXTENSIONS = Set.of("pdf", "zip");
    static final int NOTES_MAX = 500;

    private final ProjectAccess access;
    private final ProjectRepository projectRepository;
    private final ProjectWorkflowService workflow;
    private final MilestoneRepository milestoneRepository;
    private final DeliverableRepository deliverableRepository;
    private final DeliverableFileRepository fileRepository;
    private final DeliverableReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final long maxBytes;

    public DeliverableService(
            ProjectAccess access,
            ProjectRepository projectRepository,
            ProjectWorkflowService workflow,
            MilestoneRepository milestoneRepository,
            DeliverableRepository deliverableRepository,
            DeliverableFileRepository fileRepository,
            DeliverableReviewRepository reviewRepository,
            UserRepository userRepository,
            Clock clock,
            @Value("${juryflow.deliverables.max-size:25MB}") DataSize maxSize) {
        this.access = access;
        this.projectRepository = projectRepository;
        this.workflow = workflow;
        this.milestoneRepository = milestoneRepository;
        this.deliverableRepository = deliverableRepository;
        this.fileRepository = fileRepository;
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.maxBytes = maxSize.toBytes();
    }

    @Transactional(readOnly = true)
    public List<DeliverableRowResponse> listForProject(AuthenticatedUser caller, Long projectId) {
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canReadDeliverables(access.relationsOf(caller, project)),
                "You cannot see the deliverables of this project");
        List<Milestone> milestones = milestoneRepository.findByEditionIdOrderByPositionAscIdAsc(project.getEdition().getId());
        Map<Long, Deliverable> current = deliverableRepository.findCurrentOfProject(projectId).stream()
                .collect(Collectors.toMap(Deliverable::getMilestoneId, Function.identity()));
        return milestones.stream()
                .map(milestone -> new DeliverableRowResponse(
                        MilestoneResponse.from(milestone),
                        current.containsKey(milestone.getId()) ? toResponse(current.get(milestone.getId())) : null))
                .toList();
    }

    @Transactional
    public SubmissionResponse submit(
            AuthenticatedUser caller, Long projectId, Long milestoneId, String notes, UploadedFile file) {
        AccessGuard.requireStudent(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canSubmitDeliverable(access.relationsOf(caller, project)),
                "You are not a member of this project");

        String safeName = validateFile(file);
        String cleanNotes = notes == null ? "" : notes.trim();
        if (cleanNotes.length() > NOTES_MAX) {
            throw new ValidationFailedException("notes", "At most " + NOTES_MAX + " characters");
        }
        Milestone milestone = milestoneRepository.findByIdAndEditionId(milestoneId, project.getEdition().getId())
                .orElseThrow(() -> new NotFoundException("Milestone not found"));
        if (!project.getState().acceptsDeliverables()) {
            throw new ConflictException("PROJECT_NOT_OPEN", "This project is not open for submissions");
        }
        Instant now = clock.instant();
        boolean afterDeadline = now.isAfter(milestone.getDeadline());
        if (milestone.isFinal() && afterDeadline) {
            throw new ConflictException("FINAL_DEADLINE_PASSED", "The deadline for the final submission has passed");
        }
        Deliverable previous = deliverableRepository
                .findFirstByProjectIdAndMilestoneIdOrderByVersionDesc(projectId, milestoneId).orElse(null);
        if (previous != null && reviewRepository.existsByDeliverableIdAndAcknowledgedTrue(previous.getId())) {
            throw new ConflictException("ALREADY_ACKNOWLEDGED", "This deliverable was already acknowledged");
        }

        String contentType = safeName.toLowerCase(Locale.ROOT).endsWith(".pdf") ? "application/pdf" : "application/zip";
        DeliverableFile saved = fileRepository.save(new DeliverableFile(
                projectId, milestoneId, milestone.getType(), previous == null ? 1 : previous.getVersion() + 1,
                safeName, contentType, file.content(), sha256(file.content()), cleanNotes, afterDeadline,
                caller.userId(), now));

        User actor = userRepository.getReferenceById(caller.userId());
        advanceProject(project, actor, milestone, previous != null);
        return toResponse(deliverableRepository.findById(saved.getId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public FileDownload download(AuthenticatedUser caller, Long deliverableId) {
        Deliverable meta = deliverableRepository.findById(deliverableId)
                .orElseThrow(() -> new NotFoundException("Deliverable not found"));
        Project project = access.load(meta.getProjectId());
        ProjectAccess.require(ProjectPolicy.canReadDeliverables(access.relationsOf(caller, project)),
                "You cannot download this file");
        DeliverableFile file = fileRepository.findById(deliverableId).orElseThrow();
        return new FileDownload(file.getFileName(), file.getContentType(), file.getContent());
    }

    @Transactional(readOnly = true)
    public List<ReviewItemResponse> listAwaitingReview(AuthenticatedUser caller) {
        AccessGuard.requireProfessor(caller);
        List<Deliverable> waiting = deliverableRepository.findAwaitingReview(caller.userId());
        if (waiting.isEmpty()) {
            return List.of();
        }
        Map<Long, Project> projects = projectRepository
                .findAllWithDetailsByIdIn(waiting.stream().map(Deliverable::getProjectId).distinct().toList()).stream()
                .collect(Collectors.toMap(Project::getId, Function.identity()));
        return waiting.stream().map(d -> reviewItem(projects.get(d.getProjectId()), d)).toList();
    }

    @Transactional(readOnly = true)
    public ReviewItemResponse getForReview(AuthenticatedUser caller, Long deliverableId) {
        AccessGuard.requireProfessor(caller);
        Deliverable deliverable = find(deliverableId);
        Project project = access.load(deliverable.getProjectId());
        ProjectRelations relations = access.relationsOf(caller, project);
        ProjectAccess.require(ProjectPolicy.canReviewDeliverables(relations) || (relations.admin()),
                "Only the supervisor can review this deliverable");
        return reviewItem(project, deliverable);
    }

    @Transactional
    public SubmissionResponse acknowledge(AuthenticatedUser caller, Long deliverableId) {
        AccessGuard.requireProfessor(caller);
        Deliverable deliverable = find(deliverableId);
        Project project = supervisedProject(caller, deliverable);
        requireCurrent(deliverable);
        if (reviewRepository.existsByDeliverableIdAndAcknowledgedTrue(deliverableId)) {
            throw new ConflictException("ALREADY_ACKNOWLEDGED", "This deliverable was already acknowledged");
        }
        User actor = userRepository.getReferenceById(caller.userId());
        reviewRepository.save(DeliverableReview.acknowledge(deliverableId, actor, clock.instant()));
        workflow.recordAction(project, actor, "Acknowledged " + milestoneName(deliverable), null);
        return toResponse(deliverable);
    }

    @Transactional
    public SubmissionResponse comment(AuthenticatedUser caller, Long deliverableId, String text) {
        AccessGuard.requireProfessor(caller);
        Deliverable deliverable = find(deliverableId);
        Project project = supervisedProject(caller, deliverable);
        requireCurrent(deliverable);
        User actor = userRepository.getReferenceById(caller.userId());
        reviewRepository.save(DeliverableReview.comment(deliverableId, actor, text, clock.instant()));
        workflow.recordAction(project, actor, "Commented on " + milestoneName(deliverable), text.trim());
        return toResponse(deliverable);
    }

    // ---- internals ------------------------------------------------------------------------------

    /** The first submission starts the work; the final one hands the project over for the defence. */
    private void advanceProject(Project project, User actor, Milestone milestone, boolean replaced) {
        String action = (replaced ? "Replaced " : "Submitted ") + milestone.getName();
        WorkflowState state = project.getState();
        if (milestone.isFinal()) {
            if (state == WorkflowState.SUPERVISOR_ASSIGNED) {
                workflow.transition(project, WorkflowState.IN_PROGRESS, actor, "Started project work", null);
            }
            workflow.transition(project, WorkflowState.FINAL_SUBMITTED, actor, action, null);
        } else if (state == WorkflowState.SUPERVISOR_ASSIGNED) {
            workflow.transition(project, WorkflowState.IN_PROGRESS, actor, action, null);
        } else {
            workflow.recordAction(project, actor, action, null);
        }
    }

    private Project supervisedProject(AuthenticatedUser caller, Deliverable deliverable) {
        Project project = access.load(deliverable.getProjectId());
        ProjectAccess.require(ProjectPolicy.canReviewDeliverables(access.relationsOf(caller, project)),
                "Only the supervisor can review this deliverable");
        return project;
    }

    private void requireCurrent(Deliverable deliverable) {
        Deliverable latest = deliverableRepository
                .findFirstByProjectIdAndMilestoneIdOrderByVersionDesc(deliverable.getProjectId(), deliverable.getMilestoneId())
                .orElseThrow();
        if (!latest.getId().equals(deliverable.getId())) {
            throw new ConflictException("SUPERSEDED", "This file was replaced by a newer version");
        }
    }

    private Deliverable find(Long id) {
        return deliverableRepository.findById(id).orElseThrow(() -> new NotFoundException("Deliverable not found"));
    }

    private String milestoneName(Deliverable deliverable) {
        return milestoneRepository.findById(deliverable.getMilestoneId()).map(Milestone::getName).orElse("deliverable");
    }

    private ReviewItemResponse reviewItem(Project project, Deliverable deliverable) {
        Milestone milestone = milestoneRepository.findById(deliverable.getMilestoneId()).orElseThrow();
        return new ReviewItemResponse(
                ProjectResponse.from(project), MilestoneResponse.from(milestone), toResponse(deliverable));
    }

    private SubmissionResponse toResponse(Deliverable d) {
        List<DeliverableReview> reviews = reviewRepository.findAllForMilestone(d.getProjectId(), d.getMilestoneId());
        boolean acknowledged = reviews.stream().anyMatch(r -> r.isAcknowledged() && r.getDeliverableId().equals(d.getId()));
        List<CommentResponse> comments = reviews.stream()
                .filter(r -> r.getComment() != null)
                .map(r -> new CommentResponse(r.getId(), PersonRef.from(r.getAuthor()), r.getCreatedAt(), r.getComment()))
                .toList();
        User submitter = userRepository.getReferenceById(d.getSubmittedBy());
        return new SubmissionResponse(
                d.getId(), d.getProjectId(), d.getMilestoneId(), d.getVersion(), d.getSubmittedAt(),
                PersonRef.from(submitter), d.getFileName(), (d.getSizeBytes() + 1023) / 1024, d.getSizeBytes(),
                d.getContentType(), d.getSha256(), d.getNotes(),
                acknowledged ? SubmissionStatus.ACKNOWLEDGED : SubmissionStatus.SUBMITTED, d.isLate(), comments);
    }

    /** Checks name, size and content signature; returns the cleaned file name. */
    private String validateFile(UploadedFile file) {
        if (file == null || file.content() == null || file.content().length == 0) {
            throw new ValidationFailedException("file", "The file is empty");
        }
        if (file.content().length > maxBytes) {
            throw new PayloadTooLargeException("The file is larger than " + DataSize.ofBytes(maxBytes).toMegabytes() + " MB");
        }
        String name = cleanFileName(file.name());
        String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!EXTENSIONS.contains(extension)) {
            throw new ValidationFailedException("file", "Only .pdf or .zip files are accepted");
        }
        if (!hasSignature(file.content(), extension)) {
            throw new ValidationFailedException("file", "The file content does not match its ." + extension + " extension");
        }
        return name;
    }

    private static boolean hasSignature(byte[] content, String extension) {
        byte[] prefix = "pdf".equals(extension)
                ? "%PDF-".getBytes(StandardCharsets.US_ASCII)
                : new byte[] {'P', 'K', 3, 4};
        if (content.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (content[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    /** Drops any path and control characters so the name is safe to store and to send in a header. */
    static String cleanFileName(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"<>:|?*]", "").trim();
        if (name.length() > 255) {
            name = name.substring(name.length() - 255);
        }
        return name;
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
