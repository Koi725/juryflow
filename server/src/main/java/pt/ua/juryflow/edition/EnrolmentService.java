package pt.ua.juryflow.edition;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.EnrolRequest;
import pt.ua.juryflow.edition.dto.EnrolmentResult;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;
import pt.ua.juryflow.user.dto.UserResponse;

@Service
public class EnrolmentService {

    static final String TARGET_TYPE = "EDITION";

    private final EditionRepository editionRepository;
    private final EditionEnrolmentRepository enrolmentRepository;
    private final UserRepository userRepository;
    private final AdminChangeRecorder recorder;

    public EnrolmentService(
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            UserRepository userRepository,
            AdminChangeRecorder recorder) {
        this.recorder = recorder;
        this.editionRepository = editionRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listStudents(AuthenticatedUser caller, Long editionId) {
        AccessGuard.requireAdmin(caller);
        requireEdition(editionId);
        return enrolmentRepository.findByEditionIdWithStudent(editionId).stream()
                .map(enrolment -> UserResponse.from(enrolment.getStudent()))
                .toList();
    }

    /** Enrols the given students. Idempotent: students already in the edition are reported, not duplicated. */
    @Transactional
    public EnrolmentResult enrol(AuthenticatedUser caller, Long editionId, EnrolRequest request) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        Set<Long> requested = new LinkedHashSet<>(request.studentIds());
        Map<Long, User> users = userRepository.findByIdIn(requested).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        for (Long id : requested) {
            User user = users.get(id);
            if (user == null) {
                throw new NotFoundException("User " + id + " not found");
            }
            if (user.getRole() != Role.STUDENT) {
                throw new BadRequestException("User " + id + " is not a student");
            }
        }

        Set<Long> already = enrolmentRepository.findEnrolledStudentIds(editionId, requested);
        List<Long> enrolled = new ArrayList<>();
        for (Long id : requested) {
            if (!already.contains(id)) {
                enrolmentRepository.save(new EditionEnrolment(edition, users.get(id)));
                enrolled.add(id);
            }
        }
        if (!enrolled.isEmpty()) {
            record(caller, editionId, edition, "Enrolled " + enrolled.size() + " student(s), "
                    + (requested.size() - enrolled.size()) + " already enrolled");
        }
        return new EnrolmentResult(enrolled, requested.stream().filter(already::contains).toList());
    }

    @Transactional
    public void remove(AuthenticatedUser caller, Long editionId, Long studentId) {
        AccessGuard.requireAdmin(caller);
        Edition edition = requireEdition(editionId);
        if (enrolmentRepository.deleteByEditionIdAndStudentId(editionId, studentId) == 0) {
            throw new NotFoundException("Student is not enrolled in this edition");
        }
        record(caller, editionId, edition, "Removed 1 student from the edition");
    }

    private void record(AuthenticatedUser caller, Long editionId, Edition edition, String summary) {
        if (recorder == null) {
            return;
        }
        recorder.record(caller, AdminChangeKind.ENROLMENT_CHANGED, TARGET_TYPE, editionId, label(edition), summary);
    }

    private static String label(Edition edition) {
        return edition.getCourse().getCode() + " " + edition.getAcademicYear();
    }

    private Edition requireEdition(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(() -> new NotFoundException("Edition not found"));
    }
}
