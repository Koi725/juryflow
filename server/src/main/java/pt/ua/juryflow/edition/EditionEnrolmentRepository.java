package pt.ua.juryflow.edition;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EditionEnrolmentRepository extends JpaRepository<EditionEnrolment, Long> {

    @Query("select e.student.id from EditionEnrolment e where e.edition.id = :editionId and e.student.id in :studentIds")
    Set<Long> findEnrolledStudentIds(
            @Param("editionId") Long editionId, @Param("studentIds") Collection<Long> studentIds);

    @Query("select e from EditionEnrolment e join fetch e.student s where e.edition.id = :editionId order by s.fullName, s.id")
    List<EditionEnrolment> findByEditionIdWithStudent(@Param("editionId") Long editionId);

    long deleteByEditionIdAndStudentId(Long editionId, Long studentId);

    boolean existsByEditionId(Long editionId);
}
