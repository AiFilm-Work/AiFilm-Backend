package com.aifilm.infra.mysql.auth;

import com.aifilm.domain.auth.RefreshToken;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaRefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Modifying
    @Query("""
                    UPDATE RefreshToken r
                    SET r.revokedAt = :revokedAt
                    WHERE r.tokenHash = :tokenHash AND r.revokedAt IS NULL
            """)
    int revokeByTokenHash(@Param("tokenHash") String tokenHash, @Param("revokedAt") LocalDateTime revokedAt);
}
