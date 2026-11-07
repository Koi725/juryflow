package pt.ua.juryflow.criterion;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CriterionRepository extends JpaRepository<Criterion, Long> {

    List<Criterion> findByEditionIdOrderByPositionAscIdAsc(Long editionId);

    Optional<Criterion> findByIdAndEditionId(Long id, Long editionId);

    boolean existsByEditionIdAndNameIgnoreCase(Long editionId, String name);

    boolean existsByEditionIdAndNameIgnoreCaseAndIdNot(Long editionId, String name, Long id);

    @Query("select coalesce(max(c.position), 0) from Criterion c where c.edition.id = :editionId")
    int maxPosition(@Param("editionId") Long editionId);

    @Query("select coalesce(sum(c.weight), 0) from Criterion c where c.edition.id = :editionId")
    BigDecimal totalWeight(@Param("editionId") Long editionId);

    void deleteByEditionId(Long editionId);
}
