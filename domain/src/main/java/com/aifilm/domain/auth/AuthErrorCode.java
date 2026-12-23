package com.aifilm.domain.auth;

import com.aifilm.common.error.ErrorReason;
import com.aifilm.common.error.HttpStatusCodes;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorReason {

    INVALID_SOCIAL_ID_TOKEN(HttpStatusCodes.UNAUTHORIZED, "AUTH_401_1", "소셜 로그인 정보를 확인할 수 없습니다."),
    UNAUTHENTICATED(HttpStatusCodes.UNAUTHORIZED, "AUTH_401_2", "로그인이 필요합니다."),
    INVALID_REFRESH_TOKEN(HttpStatusCodes.UNAUTHORIZED, "AUTH_401_3", "다시 로그인해 주세요."),
    ACCESS_DENIED(HttpStatusCodes.FORBIDDEN, "AUTH_403_1", "접근 권한이 없습니다."),
    SOCIAL_PROVIDER_UNAVAILABLE(HttpStatusCodes.SERVICE_UNAVAILABLE, "AUTH_503_1", "소셜 로그인을 잠시 사용할 수 없습니다.");

    private final int status;
    private final String code;
    private final String message;
}
