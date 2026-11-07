package pt.ua.juryflow.audit;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.dto.LoginAuditResponse;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.web.PageResponse;

/** Records every login attempt and lets administrators read the log, newest first. */
@Service
public class LoginAuditService {

    static final int MAX_PAGE_SIZE = 100;
    private static final Logger log = LoggerFactory.getLogger(LoginAuditService.class);

    private final AuthEventRepository repository;
    private final Clock clock;

    public LoginAuditService(AuthEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Written in its own transaction so a failed login (which ends in an exception and a rollback of the caller) is
     * still recorded. A problem writing the audit row is logged and never turns a login into an error.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(Long userId, String username, String address) {
        save(AuthEvent.succeeded(userId, username, address, clock.instant()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long userId, String username, FailureReason reason, String address) {
        save(AuthEvent.failed(userId, username, reason, address, clock.instant()));
    }

    @Transactional(readOnly = true)
    public PageResponse<LoginAuditResponse> list(AuthenticatedUser caller, int page, int size) {
        AccessGuard.requireAdmin(caller);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("page must be >= 0 and size between 1 and " + MAX_PAGE_SIZE);
        }
        return PageResponse.of(
                repository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(page, size)), LoginAuditResponse::from);
    }

    private void save(AuthEvent event) {
        try {
            repository.save(event);
        } catch (RuntimeException e) {
            log.error("Could not write the login audit row", e);
        }
    }
}
