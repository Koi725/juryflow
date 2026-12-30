package pt.ua.juryflow.edition;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.edition.dto.EditionResponse;
import pt.ua.juryflow.criterion.CriterionRepository;
import pt.ua.juryflow.deliverable.DeliverableFileRepository;
import pt.ua.juryflow.milestone.MilestoneRepository;
import pt.ua.juryflow.project.ProjectRepository;

@Service
public class EditionService {

    static final String TARGET_TYPE = "EDITION";

    private final CourseRepository courseRepository;
    private final EditionRepository editionRepository;

    private final EditionEnrolmentRepository enrolmentRepository;
    private final ProjectRepository projectRepository;
    private final DeliverableFileRepository deliverableRepository;
    private final MilestoneRepository milestoneRepository;
    private final CriterionRepository criterionRepository;
    private final AdminChangeRecorder recorder;

    public EditionService(
            CourseRepository courseRepository,
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            ProjectRepository projectRepository,
            DeliverableFileRepository deliverableRepository,
            MilestoneRepository milestoneRepository,
            CriterionRepository criterionRepository,
            AdminChangeRecorder recorder) {
        this.recorder = recorder;
        this.courseRepository = courseRepository;
        this.editionRepository = editionRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.projectRepository = projectRepository;
        this.deliverableRepository = deliverableRepository;
        this.milestoneRepository = milestoneRepository;
        this.criterionRepository = criterionRepository;
    }

    @Transactional
    public EditionResponse create(AuthenticatedUser caller, Long courseId, EditionRequest request) {
        AccessGuard.requireAdmin(caller);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new NotFoundException("Course not found"));
        String academicYear = request.academicYear().trim();
        if (editionRepository.existsByCourseIdAndAcademicYear(courseId, academicYear)) {
            throw new ConflictException(
                    "Edition " + academicYear + " already exists for course " + course.getCode());
        }
        Edition saved = editionRepository.save(new Edition(course, academicYear));
        recorder.record(caller, AdminChangeKind.EDITION_CREATED, TARGET_TYPE, saved.getId(),
                label(course.getCode(), academicYear), "Created edition " + academicYear);
        return EditionResponse.from(saved);
    }

    /** Corrects the academic year; the (course, year) pair stays unique. */
    @Transactional
    public EditionResponse update(AuthenticatedUser caller, Long editionId, EditionRequest request) {
        AccessGuard.requireAdmin(caller);
        Edition edition = find(editionId);
        String academicYear = request.academicYear().trim();
        Long courseId = edition.getCourse().getId();
        if (editionRepository.existsByCourseIdAndAcademicYearAndIdNot(courseId, academicYear, editionId)) {
            throw new ConflictException(
                    "Edition " + academicYear + " already exists for course " + edition.getCourse().getCode());
        }
        String before = edition.getAcademicYear();
        edition.changeAcademicYear(academicYear);
        recorder.record(caller, AdminChangeKind.EDITION_UPDATED, TARGET_TYPE, editionId,
                label(edition.getCourse().getCode(), academicYear),
                "Academic year: " + before + " -> " + academicYear);
        return EditionResponse.from(edition);
    }

    /**
     * Only an edition that was never used can go: no enrolments, no projects and no submitted files. Its (still
     * unused) milestones and criteria are removed with it.
     */
    @Transactional
    public void delete(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireAdmin(caller);
        Edition edition = find(editionId);
        if (enrolmentRepository.existsByEditionId(editionId)
                || projectRepository.existsByEditionId(editionId)
                || deliverableRepository.existsForEdition(editionId)) {
            throw new ConflictException("EDITION_NOT_EMPTY",
                    "The edition has students, projects or submitted files and cannot be deleted");
        }
        criterionRepository.deleteByEditionId(editionId);
        milestoneRepository.deleteByEditionId(editionId);
        editionRepository.delete(edition);
        recorder.record(caller, AdminChangeKind.EDITION_DELETED, TARGET_TYPE, editionId,
                label(edition.getCourse().getCode(), edition.getAcademicYear()),
                "Deleted unused edition " + edition.getAcademicYear());
    }

    private static String label(String courseCode, String academicYear) {
        return courseCode + " " + academicYear;
    }

    @Transactional(readOnly = true)
    public List<EditionResponse> listForCourse(AuthenticatedUser caller, Long courseId) {
        AccessGuard.requireAdmin(caller);
        if (!courseRepository.existsById(courseId)) {
            throw new NotFoundException("Course not found");
        }
        return editionRepository.findByCourseIdOrderByAcademicYearDesc(courseId).stream()
                .map(EditionResponse::from)
                .toList();
    }

    /** Editions the caller takes part in: a student's enrolments, or every edition for a professor. */
    @Transactional(readOnly = true)
    public List<EditionResponse> listMine(AuthenticatedUser caller) {
        List<Edition> editions = caller.isProfessor()
                ? editionRepository.findAllByOrderByAcademicYearDescIdDesc()
                : editionRepository.findOfStudent(caller.userId());
        return editions.stream().map(EditionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EditionResponse get(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireAdmin(caller);
        return EditionResponse.from(find(editionId));
    }

    /** Loads an edition or fails with 404. Callers must already have passed their own access check. */
    Edition find(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(() -> new NotFoundException("Edition not found"));
    }
}
