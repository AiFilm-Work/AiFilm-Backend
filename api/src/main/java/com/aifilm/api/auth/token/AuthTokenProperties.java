package com.aifilm.api.auth.token;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

// AI FILM 서비스 토큰 설정. 서명 키는 환경변수로만 받고, 잘못된 값이면 앱 시작단계에서 실패한다.
@ConfigurationProperties("aifilm.token")
public record AuthTokenProperties(String accessTokenSigningKey, Duration accessTokenTtl, Duration refreshTokenTtl) {

    // HS256은 서명 키가 해시 출력크기(256비트 = 32바이트)보다 짧으면 안전하지 않다.
    private static final int MIN_SIGNING_KEY_BYTES = 32;

    public AuthTokenProperties {
        if (accessTokenSigningKey == null || accessTokenSigningKey.isBlank()) {
            throw new IllegalStateException("aifilm.token.access-token-signing-key을 설정하세요.");
        }
        if (accessTokenSigningKey.getBytes(StandardCharsets.UTF_8).length < MIN_SIGNING_KEY_BYTES) {
            throw new IllegalStateException("aifilm.token.access-token-signing-key는 32바이트 이상이어야 합니다.");
        }
        requirePositive(accessTokenTtl, "aifilm.token.access-token-ttl");
        requirePositive(refreshTokenTtl, "aifilm.token.refresh-token-ttl");
    }

    private static void requirePositive(Duration ttl, String propertyName) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalStateException(propertyName + "를 0보다 크게 설정하세요.");
        }
    }

    // JWT(Access 토큰) 서명용 HMAC 키
    SecretKey accessTokenHmacKey() {
        return new SecretKeySpec(accessTokenSigningKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    // 설정 객체가 로그에 찍혀도 서명 키가 남지 않게 가림.
    @Override
    public String toString() {
        return "AuthTokenProperties[accessTokenSigningKey=****, accessTokenTtl=" + accessTokenTtl
                + ", refreshTokenTtl=" + refreshTokenTtl + "]";
    }
}
