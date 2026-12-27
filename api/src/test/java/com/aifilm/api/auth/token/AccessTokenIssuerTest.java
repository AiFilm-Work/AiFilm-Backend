package com.aifilm.api.auth.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aifilm.domain.member.MemberRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class AccessTokenIssuerTest {

    private static final Instant NOW = Instant.parse("2026-12-05T13:06:30Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));

    private static final String ACCESS_TOKEN_SIGN_KEY = "access-token-test-signing-key-0123456789";
    private static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(30);
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);

    private static final AuthTokenProperties PROPERTIES = new AuthTokenProperties(ACCESS_TOKEN_SIGN_KEY,
            ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL);

    private static final Long MEMBER_ID = 1L;


    private final AccessTokenIssuer accessTokenIssuer = new AccessTokenIssuer(
            new AuthTokenConfig().accessTokenEncoder(PROPERTIES), PROPERTIES, FIXED_CLOCK);

    @Test
    void Access_Token에_회원_ID와_권한이_들어가고_30분_뒤에_만료된다() {
        // when
        String accessToken = accessTokenIssuer.issue(MEMBER_ID, MemberRole.MEMBER);

        // then
        Jwt jwt = decoderWith(PROPERTIES).decode(accessToken);

        assertThat(jwt.getSubject()).isEqualTo("1");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("MEMBER");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(ACCESS_TOKEN_TTL));
        assertThat(jwt.getHeaders()).containsEntry("alg", MacAlgorithm.HS256.getName());
    }

    @Test
    void 다른_서명_키로는_AccessToken을_검증할_수_없다() {
        // given
        String accessToken = accessTokenIssuer.issue(MEMBER_ID, MemberRole.MEMBER);
        AuthTokenProperties otherProperties = new AuthTokenProperties("other-test-signing-key-0123456789abcdef",
                ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL);

        // when & then
        assertThatThrownBy(() -> decoderWith(otherProperties).decode(accessToken))
                .isInstanceOf(BadJwtException.class);
    }

    // 발급한 토큰을 같은 키로 다시 읽는다. 다음 이슈의 인증 필터가 토큰을 검증하는 방식과 같다
    private static JwtDecoder decoderWith(AuthTokenProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.accessTokenHmacKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        // 기본 검사기는 실제 시계로 만료를 본다. 고정 시각 기준으로 검사해야 날짜가 지나도 깨지지 않는다
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator();
        timestampValidator.setClock(FIXED_CLOCK);
        decoder.setJwtValidator(timestampValidator);
        return decoder;
    }
}
