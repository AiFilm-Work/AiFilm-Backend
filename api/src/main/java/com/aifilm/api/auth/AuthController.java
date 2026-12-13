package com.aifilm.api.auth;

import com.aifilm.api.auth.dto.LoginResponse;
import com.aifilm.api.auth.dto.SocialLoginRequest;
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

    @PostMapping("/api/v1/auth/oauth/{provider}")
    public ApiResponse<LoginResponse> login(
            @PathVariable AuthProvider provider,
            @RequestBody @Valid SocialLoginRequest request
    ) {
        return ApiResponse.success(authService.login(provider, request.idToken()));
    }
}
