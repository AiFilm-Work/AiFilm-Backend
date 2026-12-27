package com.aifilm.api.auth.token;

import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTokenIssuer {

    private static final int TOKEN_BYTES = 32;
    // url,헤더,JSON 어디에 넣어도 깨지지 않도록 +,/,=가 없는 형식으로 만든다.
    private static final Base64.Encoder TOKEN_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthTokenProperties authTokenProperties;
    private final Clock clock;

    public String issue(Long memberId) {
        return createToken(memberId, UUID.randomUUID().toString());
    }

    public String issueInSession(Long memberId, String loginSessionId) {
        return createToken(memberId, loginSessionId);
    }

    private String createToken(Long memberId, String loginSessionId) {
        String rawToken = generateRawToken();
        LocalDateTime expiresAt = LocalDateTime.now(clock).plus(authTokenProperties.refreshTokenTtl());
        refreshTokenRepository.save(
                RefreshToken.issue(memberId, RefreshTokenHasher.hash(rawToken), loginSessionId, expiresAt)
        );
        return rawToken;
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return TOKEN_ENCODER.encodeToString(bytes);
    }
}
