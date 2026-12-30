package com.aifilm.infra.mysql.auth;

import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.auth.RevokedReason;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private final JpaRefreshTokenRepository jpaRefreshTokenRepository;

    @Override
    public RefreshToken save(RefreshToken refreshToken) {
        return jpaRefreshTokenRepository.save(refreshToken);
    }

    @Override
    public void revokeByTokenHash(String tokenHash, LocalDateTime revokedAt, RevokedReason revokedReason) {
        jpaRefreshTokenRepository.revokeByTokenHash(tokenHash, revokedAt, revokedReason);
    }

    @Override
    public boolean revokeIfValidByTokenHash(String tokenHash, LocalDateTime revokedAt, RevokedReason revokedReason) {
        return jpaRefreshTokenRepository.revokeIfValidByTokenHash(tokenHash, revokedAt, revokedReason) == 1;
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return jpaRefreshTokenRepository.findByTokenHash(tokenHash);
    }

    @Override
    public int revokeAllByLoginSessionId(String loginSessionId, LocalDateTime revokedAt, RevokedReason revokedReason) {
        return jpaRefreshTokenRepository.revokeAllByLoginSessionId(loginSessionId, revokedAt, revokedReason);
    }
}
