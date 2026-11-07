package pt.ua.juryflow.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByStudentNumber(String studentNumber);

    List<User> findByStudentNumberIn(Collection<String> studentNumbers);

    List<User> findByUsernameIn(Collection<String> usernames);

    List<User> findByIdIn(Collection<Long> ids);

    /** Locks the rows so that two concurrent schedulings involving the same professors are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id in :ids order by u.id")
    List<User> lockAllByIdIn(@Param("ids") Collection<Long> ids);

    List<User> findByRoleAndActiveTrueOrderByFullNameAscIdAsc(Role role);

    long countByAdminTrueAndActiveTrue();
}
