package com.aifilm.api.auth;

import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.api.auth.token.AuthTokenProperties;
import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.api.auth.token.RefreshTokenIssuer;
import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.auth.RevokedReason;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 재발급의 DB 작업(조건부 폐기, 재사용 시 세션 폐기, 새 토큰 저장)을 한 트랜잭션에서 한다.
// 예외를 던지면 세션 폐기까지 롤백되므로, 실패는 빈 결과로 돌려주고 401은 TokenRefreshService가 던진다.
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenRotator {

    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberAccountRepository memberAccountRepository;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenIssuer refreshTokenIssuer;
    private final AuthTokenProperties authTokenProperties;
    private final Clock clock;

    @Transactional
    public Optional<TokenRefreshResponse> rotate(String rawRefreshToken) {
        String tokenHash = RefreshTokenHasher.hash(rawRefreshToken);
        LocalDateTime now = LocalDateTime.now(clock);

        boolean revokeSucceeded = refreshTokenRepository.revokeIfValidByTokenHash(tokenHash, now,
                RevokedReason.ROTATED);

        Optional<RefreshToken> foundToken = refreshTokenRepository.findByTokenHash(tokenHash);
        if (foundToken.isEmpty()) {
            return Optional.empty();
        }
        RefreshToken refreshToken = foundToken.get();
        String loginSessionId = refreshToken.getLoginSessionId();

        if (!revokeSucceeded) {
            if (refreshToken.isRevoked()) {
                int revokedCount = refreshTokenRepository.revokeAllByLoginSessionId(
                        loginSessionId, now, RevokedReason.REUSE_DETECTED);
                logRefreshTokenReuse(refreshToken, revokedCount, now);
            }
            return Optional.empty();
        }

        MemberAccount memberAccount = memberAccountRepository.findById(refreshToken.getMemberId())
                .orElseThrow(() -> new IllegalStateException(
                        "Refresh Token의 회원이 없습니다. memberId = " + refreshToken.getMemberId()));

        return Optional.of(issueTokens(memberAccount, loginSessionId));
    }

    private static void logRefreshTokenReuse(RefreshToken reusedToken, int revokedCount, LocalDateTime now) {
        log.warn("Refresh Token 재사용 감지: memberId={}, loginSessionId={}, revokedCount={}, sinceRevokedMs={}",
                reusedToken.getMemberId(), reusedToken.getLoginSessionId(), revokedCount,
                Duration.between(reusedToken.getRevokedAt(), now).toMillis());
    }

    private TokenRefreshResponse issueTokens(MemberAccount memberAccount, String loginSessionId) {
        return new TokenRefreshResponse(
                accessTokenIssuer.issue(memberAccount.getId(), memberAccount.getRole()),
                authTokenProperties.accessTokenTtl().toSeconds(),
                refreshTokenIssuer.issueInSession(memberAccount.getId(), loginSessionId),
                authTokenProperties.refreshTokenTtl().toSeconds()
        );
    }
}
