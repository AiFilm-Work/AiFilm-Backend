package com.aifilm.api.security;

import java.util.List;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

// SecurityConfigTest 전용 컨트롤러. 실제 API와 같은 경로에 서비스 없이 바로 응답하도록 한다.
@RestController
class SecurityTestController {

    // 컨트롤러에 도달하는지 여부만 보면 됨.
    @GetMapping("/api/v1/home")
    String home() {
        return "ok";
    }

    @GetMapping("/api/v1/movies/{movieId}")
    String movie() {
        return "ok";
    }

    @PostMapping("/api/v1/auth/oauth/{provider}")
    String socialLogin() {
        return "ok";
    }

    // 인증/인가 정보까지 넘겨줌
    @GetMapping("/test/security/me")
    Map<String, Object> me(Authentication authentication) {
        List<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        return Map.of("memberId", authentication.getName(), "authorities", authorities);
    }

    // 관리자 API
    @GetMapping("/api/v1/admin/movies")
    String adminMovie() {
        return "ok";
    }

    // auth api
    @PostMapping("/api/v1/auth/refresh")
    String refreshToken() {
        return "ok";
    }

    @PostMapping("/api/v1/auth/logout")
    String logout() {
        return "ok";
    }
}
