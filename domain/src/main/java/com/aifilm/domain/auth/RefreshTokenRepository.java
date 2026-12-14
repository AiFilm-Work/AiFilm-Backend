package com.aifilm.domain.auth;

public interface RefreshTokenRepository {

    // 같은 토큰 해시가 이미 있으면 DB의 UNIQUE 위반으로 실패한다.
    RefreshToken save(RefreshToken refreshToken);
}
