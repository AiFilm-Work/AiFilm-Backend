package com.aifilm.infra.mysql.auth;

import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RevokedReason;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaRefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Modifying
    @Query("""
            UPDATE RefreshToken r
            SET r.revokedAt = :revokedAt, r.revokedReason = :revokedReason
            WHERE r.tokenHash = :tokenHash
            AND r.revokedAt IS NULL
            """)
    void revokeByTokenHash(
            @Param("tokenHash") String tokenHash,
            @Param("revokedAt") LocalDateTime revokedAt,
            @Param("revokedReason") RevokedReason revokedReason);

    @Modifying
    @Query("""
            UPDATE RefreshToken r
            SET r.revokedAt = :now, r.revokedReason = :revokedReason
            WHERE r.tokenHash = :tokenHash
            AND r.expiresAt > :now
            AND r.revokedAt IS NULL
            """)
    int revokeIfValidByTokenHash(
            @Param("tokenHash") String tokenHash,
            @Param("now") LocalDateTime now,
            @Param("revokedReason") RevokedReason revokedReason);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
            UPDATE RefreshToken r
            SET r.revokedAt = :revokedAt, r.revokedReason = :revokedReason
            WHERE r.loginSessionId = :loginSessionId
            AND r.revokedAt IS NULL
            """)
    int revokeAllByLoginSessionId(
            @Param("loginSessionId") String loginSessionId,
            @Param("revokedAt") LocalDateTime revokedAt,
            @Param("revokedReason") RevokedReason revokedReason);
}
