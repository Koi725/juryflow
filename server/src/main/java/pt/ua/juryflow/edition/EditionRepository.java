package pt.ua.juryflow.edition;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditionRepository extends JpaRepository<Edition, Long> {

    boolean existsByCourseIdAndAcademicYear(Long courseId, String academicYear);

    List<Edition> findByCourseIdOrderByAcademicYearDesc(Long courseId);
}
