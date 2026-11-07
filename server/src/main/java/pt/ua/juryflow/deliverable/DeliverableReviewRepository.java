package pt.ua.juryflow.deliverable;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliverableReviewRepository extends JpaRepository<DeliverableReview, Long> {

    boolean existsByDeliverableIdAndAcknowledgedTrue(Long deliverableId);

    /** Acknowledgements and comments on every version of a milestone's deliverable, oldest first. */
    @Query("""
            select r from DeliverableReview r join fetch r.author
            where r.deliverableId in (select d.id from Deliverable d
                                      where d.projectId = :projectId and d.milestoneId = :milestoneId)
            order by r.createdAt, r.id""")
    List<DeliverableReview> findAllForMilestone(
            @Param("projectId") Long projectId, @Param("milestoneId") Long milestoneId);

    @Query("select r.deliverableId from DeliverableReview r where r.acknowledged = true and r.deliverableId in :ids")
    List<Long> findAcknowledgedAmong(@Param("ids") Collection<Long> ids);
}
