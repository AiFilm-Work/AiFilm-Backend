package com.aifilm.domain.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "member_auth")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberAuth {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // AI FILM 내부 회원 ID
    @Column(nullable = false)
    private Long memberId;

    // 소셜 로그인 제공자 (KAKAO, GOOGLE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthProvider provider;

    // 인증 제공자가 발급한 사용자 고유 식별자
    @Column(nullable = false)
    private String providerUserId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private MemberAuth(Long memberId, AuthProvider provider, String providerUserId) {
        validateRequired(memberId, provider, providerUserId);

        this.memberId = memberId;
        this.provider = provider;
        this.providerUserId = providerUserId;
    }

    private static void validateRequired(Long memberId, AuthProvider provider, String providerUserId) {
        if (memberId == null) {
            throw new IllegalArgumentException("회원 ID는 비어있을 수 없습니다.");
        }
        if (provider == null) {
            throw new IllegalArgumentException("로그인 방식(인증 제공자)은 비어있을 수 없습니다.");
        }
        if (providerUserId == null || providerUserId.isBlank()) {
            throw new IllegalArgumentException("로그인 방식(인증 제공자)의 사용자 ID는 비어있을 수 없습니다.");
        }
    }

    public static MemberAuth connect(Long memberId, AuthProvider provider, String providerUserId) {
        return new MemberAuth(memberId, provider, providerUserId);
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
