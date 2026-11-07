package pt.ua.juryflow.grading;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FinalGradeRepository extends JpaRepository<FinalGrade, Long> {

    List<FinalGrade> findByProjectId(Long projectId);

    /** Grades of all closed projects of an edition, for comparisons between editions. */
    @Query("select f from FinalGrade f where f.projectId in (select p.id from Project p where p.edition.id = :editionId)")
    List<FinalGrade> findByEditionId(@Param("editionId") Long editionId);
}
