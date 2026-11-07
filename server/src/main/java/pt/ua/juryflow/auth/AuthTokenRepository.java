package pt.ua.juryflow.auth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthTokenRepository extends JpaRepository<AuthToken, Long> {

    @Query("select t from AuthToken t join fetch t.user where t.tokenHash = :hash")
    Optional<AuthToken> findByTokenHashWithUser(@Param("hash") String hash);

    @Modifying
    @Query("delete from AuthToken t where t.revoked = true or t.expiresAt <= :now")
    int deleteExpiredOrRevoked(@Param("now") Instant now);

    @Modifying
    @Query("update AuthToken t set t.revoked = true where t.user.id = :userId and t.id <> :keepTokenId")
    int revokeAllExcept(@Param("userId") Long userId, @Param("keepTokenId") Long keepTokenId);
}
