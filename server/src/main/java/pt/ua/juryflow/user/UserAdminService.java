package pt.ua.juryflow.user;

import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.common.web.PageResponse;
import pt.ua.juryflow.user.dto.RegisterProfessorRequest;
import pt.ua.juryflow.user.dto.RegisterStudentRequest;
import pt.ua.juryflow.user.dto.UserResponse;

/** Administrator-only user management. */
@Service
public class UserAdminService {

    static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAdminService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse registerStudent(AuthenticatedUser caller, RegisterStudentRequest request) {
        AccessGuard.requireAdmin(caller);
        String username = request.username().trim();
        String studentNumber = request.studentNumber().trim();
        if (userRepository.existsByUsername(username)) {
            throw new ConflictException("Username '" + username + "' is already taken");
        }
        if (userRepository.existsByStudentNumber(studentNumber)) {
            throw new ConflictException("Student number '" + studentNumber + "' is already registered");
        }
        User student = User.student(
                username,
                passwordEncoder.encode(request.password()),
                request.fullName(),
                request.email(),
                studentNumber);
        student.requirePasswordChange();
        return UserResponse.from(userRepository.save(student));
    }

    /** Creates a professor, optionally an administrator. The professor must change the given password at first login. */
    @Transactional
    public UserResponse createProfessor(AuthenticatedUser caller, RegisterProfessorRequest request) {
        AccessGuard.requireAdmin(caller);
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new ConflictException("Username '" + username + "' is already taken");
        }
        String hash = passwordEncoder.encode(request.password());
        User professor = request.isAdminRequested()
                ? User.adminProfessor(username, hash, request.fullName(), request.email())
                : User.professor(username, hash, request.fullName(), request.email());
        professor.requirePasswordChange();
        return UserResponse.from(userRepository.save(professor));
    }

    /** Sets or removes the administrator flag of a professor. The last active administrator cannot be removed. */
    @Transactional
    public UserResponse setAdmin(AuthenticatedUser caller, Long userId, boolean admin) {
        AccessGuard.requireAdmin(caller);
        User user = find(userId);
        if (user.getRole() != Role.PROFESSOR) {
            throw new BadRequestException("Only a professor can be an administrator");
        }
        if (admin) {
            user.grantAdmin();
        } else if (user.isAdmin()) {
            if (caller.userId().equals(userId)) {
                throw new BadRequestException("You cannot remove your own administrator rights");
            }
            if (userRepository.countByAdminTrueAndActiveTrue() <= 1) {
                throw new ConflictException("LAST_ADMIN", "The last administrator cannot be removed");
            }
            user.revokeAdmin();
        }
        return UserResponse.from(user);
    }

    /** Active professors, for choosing supervisors and jury members. Any professor may ask. */
    @Transactional(readOnly = true)
    public List<UserResponse> listProfessors(AuthenticatedUser caller) {
        AccessGuard.requireProfessor(caller);
        return userRepository.findByRoleAndActiveTrueOrderByFullNameAscIdAsc(Role.PROFESSOR).stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(
            AuthenticatedUser caller, Role role, Boolean active, String text, int page, int size) {
        AccessGuard.requireAdmin(caller);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("page must be >= 0 and size between 1 and " + MAX_PAGE_SIZE);
        }
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("fullName").and(Sort.by("id")));
        return PageResponse.of(
                userRepository.findAll(UserSpecifications.matching(role, active, text), pageRequest),
                UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse get(AuthenticatedUser caller, Long userId) {
        AccessGuard.requireAdmin(caller);
        return UserResponse.from(find(userId));
    }

    @Transactional
    public UserResponse deactivate(AuthenticatedUser caller, Long userId) {
        AccessGuard.requireAdmin(caller);
        if (caller.userId().equals(userId)) {
            throw new BadRequestException("You cannot deactivate your own account");
        }
        User user = find(userId);
        user.deactivate();
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse reactivate(AuthenticatedUser caller, Long userId) {
        AccessGuard.requireAdmin(caller);
        User user = find(userId);
        user.activate();
        return UserResponse.from(user);
    }

    private User find(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
    }
}
