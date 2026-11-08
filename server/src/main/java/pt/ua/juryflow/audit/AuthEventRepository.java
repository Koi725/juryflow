package pt.ua.juryflow.audit;

import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthEventRepository extends JpaRepository<AuthEvent, Long> {

    Page<AuthEvent> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /** Switches on the purge setting that the delete trigger of auth_events looks for, until the transaction ends. */
    @Query(value = "select set_config('juryflow.audit_purge', 'on', true)", nativeQuery = true)
    String allowPurgeInThisTransaction();

    @Modifying
    @Query("delete from AuthEvent e where e.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
