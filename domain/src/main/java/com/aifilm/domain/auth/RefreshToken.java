package com.aifilm.domain.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 회원에게 발급한 Refresh 토큰. 원문은 프론트만 갖고, 서버에는 해시만 저장한다.
@Entity
@Table(name = "refresh_token")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class RefreshToken {

    // SHA-256 해시함수 결과(32바이트)를 16진수로 쓰면 64자이다.
    private static final int TOKEN_HASH_LENGTH = 64;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, length = TOKEN_HASH_LENGTH)
    private String tokenHash;

    @Column(nullable = false, length = 36)
    private String loginSessionId;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    // 폐기되지 않았으면 null
    private LocalDateTime revokedAt;
    
    // 폐기되지 않았으면 null. 이 컬럼 추가 전이나 이전 버전으로 롤백한 동안 폐기된 토큰도 null이다
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private RevokedReason revokedReason;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private RefreshToken(Long memberId, String tokenHash, String loginSessionId, LocalDateTime expiresAt) {
        validateRequired(memberId, tokenHash, loginSessionId, expiresAt);

        this.memberId = memberId;
        this.tokenHash = tokenHash;
        this.loginSessionId = loginSessionId;
        this.expiresAt = expiresAt;
    }

    private static void validateRequired(Long memberId, String tokenHash, String loginSessionId,
            LocalDateTime expiresAt) {
        if (memberId == null) {
            throw new IllegalArgumentException("Refresh 토큰의 회원 ID는 비어있을 수 없습니다.");
        }
        if (tokenHash == null || tokenHash.length() != TOKEN_HASH_LENGTH) {
            throw new IllegalArgumentException("Refresh 토큰 해시는 SHA-256 16진수 64자여야 합니다.");
        }
        if (loginSessionId == null || loginSessionId.isBlank()) {
            throw new IllegalArgumentException("Refresh 토큰의 로그인 세션 ID는 비어있을 수 없습니다.");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("Refresh 토큰의 만료시각은 비어있을 수 없습니다.");
        }
    }

    // 새 토큰은 항상 폐기되지 않은 상태로 시작하므로, 폐기시각(revokedAt)은 받지 않고 null로 생성한다.
    public static RefreshToken issue(Long memberId, String tokenHash, String loginSessionId, LocalDateTime expiresAt) {
        return new RefreshToken(memberId, tokenHash, loginSessionId, expiresAt);
    }

    public boolean isRevoked() {
        return this.revokedAt != null;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
