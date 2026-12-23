package com.aifilm.api.auth;

import com.aifilm.api.auth.dto.LoginResponse;
import com.aifilm.api.auth.dto.LogoutRequest;
import com.aifilm.api.auth.dto.SocialLoginRequest;
import com.aifilm.api.auth.dto.TokenRefreshRequest;
import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.api.response.ApiResponse;
import com.aifilm.domain.member.AuthProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final LogoutService logoutService;
    private final TokenRefreshService tokenRefreshService;


    @PostMapping("/api/v1/auth/oauth/{provider}")
    public ApiResponse<LoginResponse> login(
            @PathVariable AuthProvider provider,
            @RequestBody @Valid SocialLoginRequest request
    ) {
        return ApiResponse.success(authService.login(provider, request.idToken()));
    }

    // 공통응답(ApiResponse)으로 응답을 통일하기 위해 204 대신 200으로 응답한다.
    @PostMapping("/api/v1/auth/logout")
    public ApiResponse<Void> logout(@RequestBody @Valid LogoutRequest request) {
        logoutService.logout(request.refreshToken());
        return ApiResponse.success(null);
    }

    @PostMapping("/api/v1/auth/refresh")
    public ApiResponse<TokenRefreshResponse> refreshToken(@RequestBody @Valid TokenRefreshRequest request) {
        return ApiResponse.success(tokenRefreshService.refreshTokens(request.refreshToken()));
    }
}
