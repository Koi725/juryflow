package pt.ua.juryflow.grading;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeRepository extends JpaRepository<Grade, Long> {

    List<Grade> findByDefenceId(Long defenceId);

    void deleteByDefenceIdAndJuryMemberId(Long defenceId, Long juryMemberId);
}
