package com.aifilm.infra.oauth;

import com.aifilm.domain.auth.SocialIdTokenVerifier;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

// 카카오/구글 ID Token 검증기를 등록한다. 서명 검증 시 필요한 공개 키는 각 제공자가 공개한 JWKS 주소에서 가져온다.
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SocialLoginProperties.class)
public class SocialLoginConfig {

    private static final String KAKAO_JWKS_URI = "https://kauth.kakao.com/.well-known/jwks.json";
    private static final Set<String> KAKAO_ISSUERS = Set.of("https://kauth.kakao.com");
    private static final String KAKAO_NICKNAME_CLAIM = "nickname";

    private static final String GOOGLE_JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";
    // 구글 ID 토큰의 iss는 https가 붙은 형태와 붙지 않은 형태 둘 다 온다
    private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");
    private static final String GOOGLE_NICKNAME_CLAIM = "name";

    private static final Duration JWKS_CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration JWKS_READ_TIMEOUT = Duration.ofSeconds(3);

    @Bean
    SocialIdTokenVerifier socialIdTokenVerifier(SocialLoginProperties properties, Clock clock) {
        RestOperations jwksClient = jwksClient();
        OidcIdTokenVerifier kakaoVerifier = new OidcIdTokenVerifier(
                jwksDecoder(KAKAO_JWKS_URI, jwksClient), KAKAO_ISSUERS,
                properties.kakao().nativeAppKey(), KAKAO_NICKNAME_CLAIM, clock
        );
        OidcIdTokenVerifier googleVerifier = new OidcIdTokenVerifier(
                jwksDecoder(GOOGLE_JWKS_URI, jwksClient), GOOGLE_ISSUERS,
                properties.google().webClientId(), GOOGLE_NICKNAME_CLAIM, clock
        );
        return new SocialIdTokenVerifierImpl(kakaoVerifier, googleVerifier);
    }

    private static NimbusJwtDecoder jwksDecoder(String jwksUri, RestOperations jwksClient) {
        return NimbusJwtDecoder.withJwkSetUri(jwksUri)
                .restOperations(jwksClient)
                .build();
    }

    private static RestOperations jwksClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(JWKS_CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(JWKS_READ_TIMEOUT);
        return new RestTemplate(requestFactory);
    }
}
