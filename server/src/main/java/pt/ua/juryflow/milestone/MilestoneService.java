package pt.ua.juryflow.milestone;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.milestone.dto.MilestoneRequest;
import pt.ua.juryflow.milestone.dto.MilestoneResponse;

@Service
public class MilestoneService {

    private final EditionRepository editionRepository;
    private final MilestoneRepository milestoneRepository;

    private final AdminChangeRecorder recorder;

    public MilestoneService(
            EditionRepository editionRepository,
            MilestoneRepository milestoneRepository,
            AdminChangeRecorder recorder) {
        this.editionRepository = editionRepository;
        this.milestoneRepository = milestoneRepository;
        this.recorder = recorder;
    }

    @Transactional(readOnly = true)
    public List<MilestoneResponse> list(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireAdmin(caller);
        requireEdition(editionId);
        return milestoneRepository.findByEditionIdOrderByPositionAscIdAsc(editionId).stream()
                .map(MilestoneResponse::from)
                .toList();
    }

    @Transactional
    public MilestoneResponse create(AuthenticatedUser caller, Long editionId, MilestoneRequest request) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        String name = request.name().trim();
        if (milestoneRepository.existsByEditionIdAndNameIgnoreCase(editionId, name)) {
            throw new ConflictException("Milestone '" + name + "' already exists in this edition");
        }
        MilestoneType type = request.type() != null ? request.type() : MilestoneType.INTERMEDIATE;
        if (type == MilestoneType.FINAL && milestoneRepository.existsByEditionIdAndType(editionId, type)) {
            throw new ConflictException("This edition already has a final milestone");
        }
        int position = request.position() != null
                ? request.position()
                : milestoneRepository.maxPosition(editionId) + 1;
        Milestone milestone = new Milestone(edition, name, request.description(), request.deadline(), position, type);
        Milestone saved = milestoneRepository.save(milestone);
        record(caller, saved, "Added milestone " + describe(saved));
        return MilestoneResponse.from(saved);
    }

    @Transactional
    public MilestoneResponse update(
            AuthenticatedUser caller, Long editionId, Long milestoneId, MilestoneRequest request) {
        AccessGuard.requireAdmin(caller);
        requireEdition(editionId);
        Milestone milestone = find(editionId, milestoneId);
        String name = request.name().trim();
        if (milestoneRepository.existsByEditionIdAndNameIgnoreCaseAndIdNot(editionId, name, milestoneId)) {
            throw new ConflictException("Milestone '" + name + "' already exists in this edition");
        }
        MilestoneType type = request.type() != null ? request.type() : milestone.getType();
        if (type == MilestoneType.FINAL
                && milestoneRepository.existsByEditionIdAndTypeAndIdNot(editionId, type, milestoneId)) {
            throw new ConflictException("This edition already has a final milestone");
        }
        int position = request.position() != null ? request.position() : milestone.getPosition();
        String before = describe(milestone);
        milestone.update(name, request.description(), request.deadline(), position, type);
        record(caller, milestone, "Changed milestone " + before + " -> " + describe(milestone));
        return MilestoneResponse.from(milestone);
    }

    @Transactional
    public void delete(AuthenticatedUser caller, Long editionId, Long milestoneId) {
        AccessGuard.requireAdmin(caller);
        requireEdition(editionId);
        Milestone milestone = find(editionId, milestoneId);
        milestoneRepository.delete(milestone);
        record(caller, milestone, "Deleted milestone " + describe(milestone));
    }

    private void record(AuthenticatedUser caller, Milestone milestone, String summary) {
        if (recorder == null) {
            return;
        }
        recorder.record(caller, AdminChangeKind.MILESTONE_CHANGED, "MILESTONE", milestone.getId(),
                milestone.getName(), summary);
    }

    private static String describe(Milestone milestone) {
        return "'" + milestone.getName() + "' (" + milestone.getType() + ", position " + milestone.getPosition()
                + ", deadline " + milestone.getDeadline() + ")";
    }

    private Edition requireEdition(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(() -> new NotFoundException("Edition not found"));
    }

    private Milestone find(Long editionId, Long milestoneId) {
        return milestoneRepository.findByIdAndEditionId(milestoneId, editionId)
                .orElseThrow(() -> new NotFoundException("Milestone not found"));
    }
}
