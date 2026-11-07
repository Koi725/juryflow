package pt.ua.juryflow.deliverable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliverableRepository extends JpaRepository<Deliverable, Long> {

    Optional<Deliverable> findFirstByProjectIdAndMilestoneIdOrderByVersionDesc(Long projectId, Long milestoneId);

    /** The latest version of each milestone's deliverable. */
    @Query("""
            select d from Deliverable d
            where d.projectId = :projectId
              and d.version = (select max(o.version) from Deliverable o
                               where o.projectId = d.projectId and o.milestoneId = d.milestoneId)""")
    List<Deliverable> findCurrentOfProject(@Param("projectId") Long projectId);

    /** Latest versions nobody acknowledged yet, for projects supervised by the given professor. */
    @Query("""
            select d from Deliverable d
            where d.projectId in (select p.id from Project p where p.supervisor.id = :supervisorId)
              and d.version = (select max(o.version) from Deliverable o
                               where o.projectId = d.projectId and o.milestoneId = d.milestoneId)
              and not exists (select r.id from DeliverableReview r where r.deliverableId = d.id and r.acknowledged = true)
            order by d.submittedAt""")
    List<Deliverable> findAwaitingReview(@Param("supervisorId") Long supervisorId);

    @Query("""
            select d.projectId, count(d) from Deliverable d
            where d.projectId in :projectIds
              and d.version = (select max(o.version) from Deliverable o
                               where o.projectId = d.projectId and o.milestoneId = d.milestoneId)
              and not exists (select r.id from DeliverableReview r where r.deliverableId = d.id and r.acknowledged = true)
            group by d.projectId""")
    List<Object[]> countAwaitingReviewByProject(@Param("projectIds") Collection<Long> projectIds);
}
