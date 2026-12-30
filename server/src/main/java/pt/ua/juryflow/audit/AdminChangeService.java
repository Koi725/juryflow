package pt.ua.juryflow.audit;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.dto.AdminChangeResponse;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.web.PageResponse;

/** Lets administrators read the admin change log, newest first. There is no way to change or delete a record. */
@Service
public class AdminChangeService {

    static final int MAX_PAGE_SIZE = 100;

    private final AdminChangeRepository repository;

    public AdminChangeService(AdminChangeRepository repository) {
        this.repository = repository;
    }

    /** All filters are optional; {@code from} and {@code to} are both inclusive. */
    @Transactional(readOnly = true)
    public PageResponse<AdminChangeResponse> list(AuthenticatedUser caller, Long personId, AdminChangeKind kind,
            Instant from, Instant to, int page, int size) {
        AccessGuard.requireAdmin(caller);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("page must be >= 0 and size between 1 and " + MAX_PAGE_SIZE);
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("from must not be after to");
        }
        Sort newestFirst = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"));
        return PageResponse.of(
                repository.findAll(filter(personId, kind, from, to), PageRequest.of(page, size, newestFirst)),
                AdminChangeResponse::from);
    }

    static Specification<AdminChange> filter(Long personId, AdminChangeKind kind, Instant from, Instant to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (personId != null) {
                predicates.add(cb.equal(root.get("actorId"), personId));
            }
            if (kind != null) {
                predicates.add(cb.equal(root.get("kind"), kind));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<Instant>get("occurredAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<Instant>get("occurredAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
