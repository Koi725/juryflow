package pt.ua.juryflow.grading;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JurySubmissionRepository extends JpaRepository<JurySubmission, Long> {

    List<JurySubmission> findByDefenceId(Long defenceId);

    boolean existsByDefenceIdAndJuryMemberId(Long defenceId, Long juryMemberId);

    /** True when any jury member of any project of the edition already submitted a sheet. */
    @Query(value = """
            select exists (select 1
                           from jury_submissions s
                                    join defences d on d.id = s.defence_id
                                    join projects p on p.id = d.project_id
                           where p.edition_id = :editionId)
            """, nativeQuery = true)
    boolean existsForEdition(@Param("editionId") Long editionId);
}
