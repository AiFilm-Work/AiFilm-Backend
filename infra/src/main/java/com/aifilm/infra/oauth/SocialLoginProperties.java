package com.aifilm.infra.oauth;

import org.springframework.boot.context.properties.ConfigurationProperties;

// 카카오/구글이 AI FILM에 발급한 앱 식별자. ID 토큰의 aud가 이 값과 같은지 검증한다.
@ConfigurationProperties("aifilm.auth")
public record SocialLoginProperties(Kakao kakao, Google google) {

    // 앱 시작단계에서 설정값이 없으면 곧바로 종료
    public SocialLoginProperties {
        if (kakao == null || isBlank(kakao.nativeAppKey())) {
            throw new IllegalStateException("aifilm.auth.kakao.native-app-key를 설정하세요.");
        }
        if (google == null || isBlank(google.webClientId())) {
            throw new IllegalStateException("aifilm.auth.google.web-client-id를 설정하세요.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // 카카오 개발자 콘솔의 네이티브 앱키
    public record Kakao(String nativeAppKey) {
    }

    // Google Cloud 콘솔의 웹 애플리케이션 클라이언트 ID
    public record Google(String webClientId) {
    }
}
