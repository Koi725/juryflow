package pt.ua.juryflow.defence;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DefenceRepository extends JpaRepository<Defence, Long> {

    @EntityGraph(attributePaths = {"jury", "jury.professor", "project"})
    Optional<Defence> findByProjectId(Long projectId);

    @EntityGraph(attributePaths = {"jury", "jury.professor", "project"})
    @Query("select d from Defence d order by d.startsAt, d.id")
    List<Defence> findAllWithJury();

    @EntityGraph(attributePaths = {"jury", "jury.professor", "project"})
    @Query("select d from Defence d where d.id in (select j.defence.id from DefenceJuryMember j where j.professor.id = :professorId) order by d.startsAt, d.id")
    List<Defence> findJuriedBy(@Param("professorId") Long professorId);

    @Query("select j.professor.id from DefenceJuryMember j where j.defence.project.id = :projectId")
    Set<Long> findJuryMemberIds(@Param("projectId") Long projectId);

    @Query("select d.project.id from Defence d where d.project.id in :projectIds")
    List<Long> findScheduledProjectIds(@Param("projectIds") Collection<Long> projectIds);

    /** Defences of other projects that have one of the professors on the jury and start inside the window. */
    @EntityGraph(attributePaths = {"jury", "jury.professor", "project"})
    @Query("""
            select distinct d from Defence d join d.jury j
            where j.professor.id in :professorIds and d.project.id <> :projectId
              and d.startsAt >= :from and d.startsAt < :to""")
    List<Defence> findJuryDefencesStartingBetween(
            @Param("professorIds") Collection<Long> professorIds,
            @Param("projectId") Long projectId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    /** Serializes grading of one defence, so the last jury member to submit is detected exactly once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Defence d where d.id = :id")
    Optional<Defence> lockById(@Param("id") Long id);
}
