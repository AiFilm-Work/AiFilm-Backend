package com.aifilm.api.auth;

import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.auth.RevokedReason;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LogoutService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Transactional
    public void logout(String rawRefreshToken) {
        String tokenHash = RefreshTokenHasher.hash(rawRefreshToken);
        refreshTokenRepository.revokeByTokenHash(tokenHash, LocalDateTime.now(clock), RevokedReason.LOGGED_OUT);
    }
}
