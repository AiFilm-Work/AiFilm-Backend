package com.aifilm.api.security;

import com.aifilm.api.response.ApiResponse;
import com.aifilm.common.error.ErrorReason;
import com.aifilm.domain.auth.AuthErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

// Security 필터에서 발생한 인증/인가 실패 예외는 컨트롤러 밖에서 나서 GlobalExceptionHandler까지 오지 않는다.
// 따라서 Spring Security의 오류 응답 처리 방식을 AI FILM의 공통 응답 형식에 맞게 재정의한다.
@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityErrorResponseHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    // 인증되지 않은 사용자가 인증이 필요한 자원에 접근한 경우 (401)
    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        writeHttpServletErrorResponse(response, AuthErrorCode.UNAUTHENTICATED, authException);
    }

    // 인증된 사용자가 필요한 권한 없이 자원에 접근한 경우 (403)
    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {
        writeHttpServletErrorResponse(response, AuthErrorCode.ACCESS_DENIED, accessDeniedException);
    }

    private void writeHttpServletErrorResponse(HttpServletResponse response, ErrorReason errorReason, Exception e)
            throws IOException {
        log.warn("[{}] {}: {}", errorReason.getCode(), e.getClass().getSimpleName(), e.getMessage());

        // HttpServletResponse에 상태코드, 헤더, JSON 응답 본문을 직접 작성한다.
        response.setStatus(errorReason.getStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(errorReason));
    }
}
