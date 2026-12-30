package pt.ua.juryflow.criterion;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.criterion.dto.CriteriaReplaceRequest;
import pt.ua.juryflow.criterion.dto.CriteriaResponse;
import pt.ua.juryflow.criterion.dto.CriterionRequest;
import pt.ua.juryflow.criterion.dto.CriterionResponse;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.grading.JurySubmissionRepository;

/**
 * Weights are percentages and must add up to exactly 100 per edition. Criteria are edited one at a time, so a single
 * create/update only guarantees the total never exceeds 100; {@link #replaceAll} sets the whole set and requires 100.
 * Once a jury sheet of the edition is submitted, every change is refused with 409 CRITERIA_LOCKED.
 */
@Service
public class CriterionService {

    public static final BigDecimal FULL_WEIGHT = new BigDecimal("100");

    private final EditionRepository editionRepository;
    private final CriterionRepository criterionRepository;
    private final JurySubmissionRepository submissionRepository;
    private final AdminChangeRecorder recorder;

    public CriterionService(
            EditionRepository editionRepository,
            CriterionRepository criterionRepository,
            JurySubmissionRepository submissionRepository,
            AdminChangeRecorder recorder) {
        this.recorder = recorder;
        this.editionRepository = editionRepository;
        this.criterionRepository = criterionRepository;
        this.submissionRepository = submissionRepository;
    }

    @Transactional(readOnly = true)
    public CriteriaResponse list(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireAdmin(caller);
        requireEdition(editionId);
        return respond(editionId);
    }

    @Transactional
    public CriterionResponse create(AuthenticatedUser caller, Long editionId, CriterionRequest request) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        requireUnlocked(editionId);
        String name = request.name().trim();
        if (criterionRepository.existsByEditionIdAndNameIgnoreCase(editionId, name)) {
            throw new ConflictException("Criterion '" + name + "' already exists in this edition");
        }
        requireTotalAtMost100(criterionRepository.totalWeight(editionId).add(request.weight()));
        int position = request.position() != null ? request.position() : criterionRepository.maxPosition(editionId) + 1;
        Criterion criterion = new Criterion(
                edition, name, request.weight(), request.scaleMin(), request.scaleMax(), position);
        Criterion saved = criterionRepository.save(criterion);
        record(caller, edition, "Added criterion " + describe(saved));
        return CriterionResponse.from(saved);
    }

    @Transactional
    public CriterionResponse update(
            AuthenticatedUser caller, Long editionId, Long criterionId, CriterionRequest request) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        requireUnlocked(editionId);
        Criterion criterion = find(editionId, criterionId);
        String name = request.name().trim();
        if (criterionRepository.existsByEditionIdAndNameIgnoreCaseAndIdNot(editionId, name, criterionId)) {
            throw new ConflictException("Criterion '" + name + "' already exists in this edition");
        }
        BigDecimal others = criterionRepository.totalWeight(editionId).subtract(criterion.getWeight());
        requireTotalAtMost100(others.add(request.weight()));
        int position = request.position() != null ? request.position() : criterion.getPosition();
        String before = describe(criterion);
        criterion.update(name, request.weight(), request.scaleMin(), request.scaleMax(), position);
        record(caller, edition, "Changed criterion " + before + " -> " + describe(criterion));
        return CriterionResponse.from(criterion);
    }

    @Transactional
    public void delete(AuthenticatedUser caller, Long editionId, Long criterionId) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        requireUnlocked(editionId);
        Criterion criterion = find(editionId, criterionId);
        criterionRepository.delete(criterion);
        record(caller, edition, "Deleted criterion " + describe(criterion));
    }

    private void record(AuthenticatedUser caller, Edition edition, String summary) {
        if (recorder == null) {
            return;
        }
        recorder.record(caller, AdminChangeKind.CRITERIA_CHANGED, "EDITION", edition.getId(),
                edition.getCourse().getCode() + " " + edition.getAcademicYear(), summary);
    }

    private static String describe(Criterion criterion) {
        return "'" + criterion.getName() + "' (weight " + criterion.getWeight().stripTrailingZeros().toPlainString()
                + ", scale " + criterion.getScaleMin().stripTrailingZeros().toPlainString() + "-"
                + criterion.getScaleMax().stripTrailingZeros().toPlainString() + ")";
    }

    /** Replaces the whole criteria set of the edition in one step. Weights must add up to exactly 100. */
    @Transactional
    public CriteriaResponse replaceAll(AuthenticatedUser caller, Long editionId, CriteriaReplaceRequest request) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        requireUnlocked(editionId);

        BigDecimal total = BigDecimal.ZERO;
        Set<String> names = new HashSet<>();
        for (CriterionRequest item : request.criteria()) {
            if (!names.add(item.name().trim().toLowerCase())) {
                throw new BadRequestException("Duplicate criterion name '" + item.name().trim() + "'");
            }
            total = total.add(item.weight());
        }
        if (total.compareTo(FULL_WEIGHT) != 0) {
            throw new BadRequestException("Criterion weights must add up to 100 (they add up to " + total.stripTrailingZeros().toPlainString() + ")");
        }

        long before = criterionRepository.findByEditionIdOrderByPositionAscIdAsc(editionId).size();
        criterionRepository.deleteByEditionId(editionId);
        criterionRepository.flush();
        int next = 1;
        for (CriterionRequest item : request.criteria()) {
            int position = item.position() != null ? item.position() : next;
            criterionRepository.save(new Criterion(
                    edition, item.name(), item.weight(), item.scaleMin(), item.scaleMax(), position));
            next++;
        }
        record(caller, edition, "Replaced the criteria: " + before + " -> " + request.criteria().size()
                + " criteria, weights add up to 100");
        return respond(editionId);
    }

    private CriteriaResponse respond(Long editionId) {
        criterionRepository.flush();
        List<CriterionResponse> criteria = criterionRepository.findByEditionIdOrderByPositionAscIdAsc(editionId).stream()
                .map(CriterionResponse::from)
                .toList();
        return CriteriaResponse.of(criteria, criterionRepository.totalWeight(editionId), submissionRepository.existsForEdition(editionId));
    }

    /** After the first submitted jury sheet the criteria are part of the graded record and cannot change. */
    private void requireUnlocked(Long editionId) {
        if (submissionRepository.existsForEdition(editionId)) {
            throw new ConflictException("CRITERIA_LOCKED",
                    "Grades were already submitted in this edition, so its criteria can no longer be changed");
        }
    }

    private static void requireTotalAtMost100(BigDecimal total) {
        if (total.compareTo(FULL_WEIGHT) > 0) {
            throw new BadRequestException("Criterion weights cannot add up to more than 100 (would be "
                    + total.stripTrailingZeros().toPlainString() + ")");
        }
    }

    private Edition requireEdition(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(() -> new NotFoundException("Edition not found"));
    }

    private Criterion find(Long editionId, Long criterionId) {
        return criterionRepository.findByIdAndEditionId(criterionId, editionId)
                .orElseThrow(() -> new NotFoundException("Criterion not found"));
    }
}
