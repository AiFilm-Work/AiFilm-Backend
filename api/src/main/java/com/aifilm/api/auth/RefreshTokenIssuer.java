package com.aifilm.api.auth;

import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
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
        String rawToken = generateRawToken();
        LocalDateTime expiresAt = LocalDateTime.now(clock).plus(authTokenProperties.refreshTokenTtl());
        refreshTokenRepository.save(
                RefreshToken.issue(memberId, hash(rawToken), UUID.randomUUID().toString(), expiresAt)
        );
        return rawToken;
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return TOKEN_ENCODER.encodeToString(bytes);
    }

    // 원문이 이미 추측할 수 없는 32바이트 난수라 비밀번호용 느린 해시(bcrypt)가 필요 없다
    // 같은 원문은 항상 같은 해시가 되므로, 재발급 때 받은 토큰을 해시해 바로 조회할 수 있다
    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // 모든 JVM은 SHA-256을 제공해야 하므로 실행 환경이 잘못된 경우다
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
