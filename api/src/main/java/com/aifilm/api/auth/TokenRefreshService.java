package com.aifilm.api.auth;

import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.api.auth.token.AuthTokenProperties;
import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.api.auth.token.RefreshTokenIssuer;
import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenRefreshService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberAccountRepository memberAccountRepository;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenIssuer refreshTokenIssuer;
    private final AuthTokenProperties authTokenProperties;
    private final Clock clock;

    @Transactional
    public TokenRefreshResponse refreshTokens(String rawRefreshToken) {
        String tokenHash = RefreshTokenHasher.hash(rawRefreshToken);
        LocalDateTime now = LocalDateTime.now(clock);
        boolean revokeSucceeded = refreshTokenRepository.revokeIfValidByTokenHash(tokenHash, now);

        RefreshToken foundToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));
        String loginSessionId = foundToken.getLoginSessionId();

        // 재발급할 수 없는 토큰(이미 폐기되었거나 만료된 토큰)이다. 이미 폐기된 토큰이면 재사용으로 보고 세션을 끊는다
        if (!revokeSucceeded) {
            if (foundToken.isRevoked()) {
                int revokedCount = refreshTokenRepository.revokeAllByLoginSessionId(loginSessionId, now);
                logRefreshTokenReuse(foundToken, revokedCount, now);
            }
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        MemberAccount memberAccount = memberAccountRepository.findById(foundToken.getMemberId())
                .orElseThrow(() -> new IllegalStateException(
                        "Refresh Token의 회원이 없습니다. memberId = " + foundToken.getMemberId()));

        return issueTokens(memberAccount, loginSessionId);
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
