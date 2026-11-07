package pt.ua.juryflow.project;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectEventRepository extends JpaRepository<ProjectEvent, Long> {

    @Query("select e from ProjectEvent e join fetch e.actor where e.project.id = :projectId order by e.createdAt desc, e.id desc")
    List<ProjectEvent> findHistory(@Param("projectId") Long projectId);

    /** When the project entered {@code state}, or null if it never did. */
    @Query("select max(e.createdAt) from ProjectEvent e where e.project.id = :projectId and e.toState = :state")
    Instant findWhenEntered(@Param("projectId") Long projectId, @Param("state") WorkflowState state);
}
