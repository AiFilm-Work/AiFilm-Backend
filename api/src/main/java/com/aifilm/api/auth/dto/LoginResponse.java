package com.aifilm.api.auth.dto;

// 유효 시간은 만료 시각이 아니라 남은 초로 준다. 앱 기기의 시계가 서버와 달라도 그대로 쓸 수 있다
public record LoginResponse(
        String accessToken,
        long accessTokenExpiresIn,
        String refreshToken,
        long refreshTokenExpiresIn,
        boolean isNewMember
) {
}
