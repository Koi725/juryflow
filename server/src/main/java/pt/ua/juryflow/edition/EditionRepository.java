package pt.ua.juryflow.edition;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditionRepository extends JpaRepository<Edition, Long> {

    boolean existsByCourseIdAndAcademicYear(Long courseId, String academicYear);

    boolean existsByCourseIdAndAcademicYearAndIdNot(Long courseId, String academicYear, Long id);

    List<Edition> findByCourseIdOrderByAcademicYearDesc(Long courseId);

    List<Edition> findAllByOrderByAcademicYearDescIdDesc();

    @Query("select e.edition from EditionEnrolment e where e.student.id = :studentId order by e.edition.academicYear desc, e.edition.id desc")
    List<Edition> findOfStudent(@Param("studentId") Long studentId);
}
