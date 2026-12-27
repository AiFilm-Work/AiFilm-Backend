package com.aifilm.api.auth.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class RefreshTokenHasher {

    private RefreshTokenHasher() {
    }

    // 원문이 이미 추측할 수 없는 32바이트 난수라 비밀번호용 느린 해시(bcrypt)가 필요 없다
    // 같은 원문은 항상 같은 해시가 되므로, 재발급 때 받은 토큰을 해시해 바로 조회할 수 있다
    public static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // 모든 JVM은 SHA-256을 제공해야 하므로 실행 환경이 잘못된 경우다
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
