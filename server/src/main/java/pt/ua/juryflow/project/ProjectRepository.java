package pt.ua.juryflow.project;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByEditionId(Long editionId);

    /** The project row alone, locked {@code FOR UPDATE} until the transaction ends (no joins: PostgreSQL cannot lock those). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id")
    Optional<Project> lockById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"edition", "edition.course", "supervisor", "members", "members.student"})
    @Query("select p from Project p where p.id = :id")
    Optional<Project> findWithDetailsById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"edition", "edition.course", "supervisor", "members", "members.student"})
    List<Project> findByStateInOrderByUpdatedAtDescIdDesc(Collection<WorkflowState> states);

    @EntityGraph(attributePaths = {"edition", "edition.course", "supervisor", "members", "members.student"})
    List<Project> findBySupervisorIdOrderByUpdatedAtDescIdDesc(Long supervisorId);

    @EntityGraph(attributePaths = {"edition", "edition.course", "supervisor", "members", "members.student"})
    @Query("select distinct p from Project p join p.members m where m.student.id = :studentId order by p.updatedAt desc, p.id desc")
    List<Project> findOfStudent(@Param("studentId") Long studentId);

    @EntityGraph(attributePaths = {"edition", "edition.course", "supervisor", "members", "members.student"})
    @Query("select p from Project p where p.id in :ids order by p.id")
    List<Project> findAllWithDetailsByIdIn(@Param("ids") Collection<Long> ids);

    /** Students of the edition who currently belong to a project that has not been rejected. */
    @Query("select m.student.id from ProjectMember m where m.edition.id = :editionId and m.active = true")
    List<Long> findActiveStudentIds(@Param("editionId") Long editionId);

    @Query("""
            select m.student.id from ProjectMember m
            where m.edition.id = :editionId and m.active = true and m.project.id <> :projectId""")
    List<Long> findActiveStudentIdsExcept(@Param("editionId") Long editionId, @Param("projectId") Long projectId);
}
