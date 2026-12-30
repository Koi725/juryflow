package pt.ua.juryflow.audit;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminChangeRepository extends JpaRepository<AdminChange, Long>, JpaSpecificationExecutor<AdminChange> {

    /** Only for the retention job, inside a transaction that switched on the purge setting. */
    @Modifying
    @Query("delete from AdminChange c where c.occurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
