package pt.ua.juryflow.grading;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JurySubmissionRepository extends JpaRepository<JurySubmission, Long> {

    List<JurySubmission> findByDefenceId(Long defenceId);

    boolean existsByDefenceIdAndJuryMemberId(Long defenceId, Long juryMemberId);
}
