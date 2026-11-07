package pt.ua.juryflow.deliverable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliverableFileRepository extends JpaRepository<DeliverableFile, Long> {

    /** True when any milestone of the edition already has a submitted file. */
    @Query("select count(d) > 0 from DeliverableFile d where d.milestoneId in "
            + "(select m.id from Milestone m where m.edition.id = :editionId)")
    boolean existsForEdition(@Param("editionId") Long editionId);
}
