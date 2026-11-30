package com.aifilm.domain.auth;

// 인증 제공자(카카오/구글)가 ID 토큰으로 보증하여 알려준 사용자 정보
// 닉네임과 프로필 이미지는 사용자가 동의하지 않았으면 null이다.
public record SocialUser(String providerUserId, String nickname, String profileImageUrl) {
}
