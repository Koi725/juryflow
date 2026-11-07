package pt.ua.juryflow.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByStudentNumber(String studentNumber);

    List<User> findByStudentNumberIn(Collection<String> studentNumbers);

    List<User> findByUsernameIn(Collection<String> usernames);

    List<User> findByIdIn(Collection<Long> ids);
}
