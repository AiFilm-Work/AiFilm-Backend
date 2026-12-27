package com.aifilm.infra.oauth;

import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import com.aifilm.domain.auth.SocialUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class OidcIdTokenVerifier {

    // 카카오/구글 서버와 aifilm 서버의 시계가 조금 달라도 방금 발급된 토큰이 거부되지 않게 허용하는 오차
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(1);
    private static final String PICTURE_CLAIM = "picture";

    private final JwtDecoder decoder;
    private final String nicknameClaim;

    OidcIdTokenVerifier(NimbusJwtDecoder decoder, Set<String> issuers, String audience, String nicknameClaim,
            Clock clock) {
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(CLOCK_SKEW);
        timestampValidator.setClock(clock);

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestampValidator,
                // OIDC ID 토큰의 필수 클레임. 없으면 통과시키지 않는다
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<String>(
                        JwtClaimNames.SUB,
                        sub -> sub != null && !sub.isBlank()
                ),
                // 발급한 곳이 카카오/구글인지. 구글은 두 가지 형태로 오므로 목록으로 비교한다
                new JwtClaimValidator<Object>(
                        JwtClaimNames.ISS,
                        iss -> iss != null && issuers.contains(iss.toString())
                ),
                // 우리 앱을 위해 발급된 토큰인지. 다른 앱용으로 발급된 진짜 토큰을 가져와 로그인하는 것을 막는다
                new JwtClaimValidator<Collection<String>>(
                        JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(audience))
        ));
        this.decoder = decoder;
        this.nicknameClaim = nicknameClaim;
    }

    SocialUser verify(String idToken) {
        Jwt jwt = decode(idToken);
        return new SocialUser(jwt.getSubject(), jwt.getClaimAsString(nicknameClaim),
                jwt.getClaimAsString(PICTURE_CLAIM));
    }

    private Jwt decode(String idToken) {
        try {
            return decoder.decode(idToken);
        } catch (BadJwtException e) {
            // 토큰 자체가 잘못됐으므로 다시 로그인해야 한다
            throw new BusinessException(AuthErrorCode.INVALID_SOCIAL_ID_TOKEN, e);
        } catch (JwtException e) {
            // 공개 키(JWKS)를 가져오지 못한 경우 등. 사용자 잘못이 아니므로 401과 나눠 잠시 후 다시 시도하게 한다
            throw new BusinessException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE, e);
        }
    }
}
