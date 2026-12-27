package com.aifilm.domain.auth;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RefreshTokenRepository {

    // 같은 토큰 해시가 이미 있으면 DB의 UNIQUE 위반으로 실패한다.
    RefreshToken save(RefreshToken refreshToken);

    void revokeByTokenHash(String tokenHash, LocalDateTime revokedAt);

    // 폐기되지 않았고, 만료되지 않은 토큰이면 now로 폐기하고 true를 반환한다.
    boolean revokeIfValidByTokenHash(String tokenHash, LocalDateTime now);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // 같은 로그인 세션에서, 아직 폐기되지 않은 토큰을 모두 폐기하고, 폐기한 개수를 반환한다.
    int revokeAllByLoginSessionId(String loginSessionId, LocalDateTime revokedAt);
}
