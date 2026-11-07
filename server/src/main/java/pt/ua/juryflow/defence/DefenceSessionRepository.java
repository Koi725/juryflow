package pt.ua.juryflow.defence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DefenceSessionRepository extends JpaRepository<DefenceSession, Long> {

    Optional<DefenceSession> findByDefenceId(Long defenceId);
}
