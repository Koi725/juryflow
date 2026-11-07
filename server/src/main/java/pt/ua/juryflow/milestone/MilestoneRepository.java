package pt.ua.juryflow.milestone;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {

    List<Milestone> findByEditionIdOrderByPositionAscIdAsc(Long editionId);

    Optional<Milestone> findByIdAndEditionId(Long id, Long editionId);

    boolean existsByEditionIdAndType(Long editionId, MilestoneType type);

    boolean existsByEditionIdAndTypeAndIdNot(Long editionId, MilestoneType type, Long id);

    List<Milestone> findByEditionIdAndType(Long editionId, MilestoneType type);

    boolean existsByEditionIdAndNameIgnoreCase(Long editionId, String name);

    boolean existsByEditionIdAndNameIgnoreCaseAndIdNot(Long editionId, String name, Long id);

    @Query("select coalesce(max(m.position), 0) from Milestone m where m.edition.id = :editionId")
    int maxPosition(@Param("editionId") Long editionId);

    void deleteByEditionId(Long editionId);
}
