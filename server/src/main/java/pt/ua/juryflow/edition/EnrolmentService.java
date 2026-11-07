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

    private final EditionRepository editionRepository;
    private final EditionEnrolmentRepository enrolmentRepository;
    private final UserRepository userRepository;

    public EnrolmentService(
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            UserRepository userRepository) {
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
        return new EnrolmentResult(enrolled, requested.stream().filter(already::contains).toList());
    }

    @Transactional
    public void remove(AuthenticatedUser caller, Long editionId, Long studentId) {
        AccessGuard.requireAdmin(caller);
        requireEdition(editionId);
        if (enrolmentRepository.deleteByEditionIdAndStudentId(editionId, studentId) == 0) {
            throw new NotFoundException("Student is not enrolled in this edition");
        }
    }

    private Edition requireEdition(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(() -> new NotFoundException("Edition not found"));
    }
}
