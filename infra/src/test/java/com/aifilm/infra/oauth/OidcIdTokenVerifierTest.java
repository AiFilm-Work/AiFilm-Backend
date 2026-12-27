package com.aifilm.infra.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import com.aifilm.domain.auth.SocialUser;
import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class OidcIdTokenVerifierTest {

    // 검증기가 "지금"으로 쓰는 시각. 토큰의 만료 시각도 이 값을 기준으로 정한다
    private static final Instant NOW = Instant.parse("2026-11-30T05:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static final String KAKAO_ISSUER = "https://kauth.kakao.com";
    private static final String KAKAO_APP_KEY = "3f2a9c1e7b4d8a6f0e5c2b9d1a7f4e3c";
    private static final String KAKAO_USER_ID = "4012345678";
    private static final String NICKNAME = "닉네임123";
    private static final String PROFILE_IMAGE_URL = "https://k.kakaocdn.net/dn/profile/img_640x640.jpg";

    private static final TestIdTokenSigner TEST_ID_TOKEN_SIGNER = new TestIdTokenSigner();

    private JWTClaimsSet.Builder kakaoClaims;
    private OidcIdTokenVerifier kakaoVerifier;

    @BeforeEach
    void setUp() {
        kakaoClaims = new JWTClaimsSet.Builder()
                .issuer(KAKAO_ISSUER)
                .audience(KAKAO_APP_KEY)
                .subject(KAKAO_USER_ID)
                // 발급은 5분 전. 만료 테스트가 exp를 과거로 옮겨도 iat보다 뒤여야 Jwt 객체가 만들어진다(exp > iat 검사)
                .issueTime(Date.from(NOW.minus(Duration.ofMinutes(5))))
                .expirationTime(Date.from(NOW.plus(Duration.ofHours(1))))
                .claim("nickname", NICKNAME)
                .claim("picture", PROFILE_IMAGE_URL);

        kakaoVerifier = new OidcIdTokenVerifier(
                NimbusJwtDecoder.withPublicKey(TEST_ID_TOKEN_SIGNER.publicKey()).build(),
                Set.of(KAKAO_ISSUER),
                KAKAO_APP_KEY,
                "nickname",
                FIXED_CLOCK
        );
    }

    @Test
    void 우리_앱용으로_발급된_ID_토큰이면_사용자_정보를_꺼낼_수_있다() {
        // given
        String idToken = TEST_ID_TOKEN_SIGNER.sign(kakaoClaims.build());

        // when
        SocialUser socialUser = kakaoVerifier.verify(idToken);

        // then
        assertThat(socialUser.providerUserId()).isEqualTo(KAKAO_USER_ID);
        assertThat(socialUser.nickname()).isEqualTo(NICKNAME);
        assertThat(socialUser.profileImageUrl()).isEqualTo(PROFILE_IMAGE_URL);
    }

    @Test
    void 다른_키로_서명된_ID_토큰이면_실패한다() {
        // given
        TestIdTokenSigner otherSigner = new TestIdTokenSigner();
        String idToken = otherSigner.sign(kakaoClaims.build());

        // when & then
        assertFailsWith(kakaoVerifier, idToken, AuthErrorCode.INVALID_SOCIAL_ID_TOKEN);
    }

    @Test
    void 다른_앱용으로_발급된_ID_토큰이면_실패한다() {
        // given
        // 다른 카카오 앱에 발급된 진짜 토큰을 가져옴. 서명은 정상인데 aud가 다름.
        String idToken = TEST_ID_TOKEN_SIGNER.sign(kakaoClaims.audience("9d8c7b6a5f4e3d2c1b0a9f8e7d6c5b4a").build());

        // when & then
        assertFailsWith(kakaoVerifier, idToken, AuthErrorCode.INVALID_SOCIAL_ID_TOKEN);
    }

    @Test
    void 발급한_곳이_카카오가_아니면_실패한다() {
        // given
        String idToken = TEST_ID_TOKEN_SIGNER.sign(kakaoClaims.issuer("https://example.com").build());

        // when & then
        assertFailsWith(kakaoVerifier, idToken, AuthErrorCode.INVALID_SOCIAL_ID_TOKEN);
    }

    @Test
    void 만료되고_1분이_지난_ID토큰이면_실패한다() {
        // given
        // 검증기는 서버 간 시계 차이로 딱 1분까지는 봐준다.
        String idToken = TEST_ID_TOKEN_SIGNER.sign(kakaoClaims.expirationTime(Date.from(NOW.minusSeconds(61))).build());

        // when & then
        assertFailsWith(kakaoVerifier, idToken, AuthErrorCode.INVALID_SOCIAL_ID_TOKEN);
    }

    @Test
    void 만료되고_1분이_지나지_않았으면_시계_차이를_감안해_통과한다() {
        // given
        // 이미 30초 전에 만료됐지만 1분 안이라 통과해야 한다
        String idToken = TEST_ID_TOKEN_SIGNER.sign(kakaoClaims.expirationTime(Date.from(NOW.minusSeconds(30))).build());

        // when
        SocialUser socialUser = kakaoVerifier.verify(idToken);

        // then
        assertThat(socialUser.providerUserId()).isEqualTo(KAKAO_USER_ID);
    }

    @Test
    void ID_토큰_형식이_아니면_실패한다() {
        // when & then
        // "헤더.클레임.서명" 모양이 아닌 아무 문자열이 idToken으로 들어온 경우
        assertFailsWith(kakaoVerifier, "not-an-id-token", AuthErrorCode.INVALID_SOCIAL_ID_TOKEN);
    }

    @Test
    void 공개키를_가져오지_못하면_잠시_사용할_수_없다고_실패한다() {
        // given
        // 아무 서버도 받지 않는 로컬 포트라 연결이 바로 거부된다. 외부 네트워크는 쓰지 않는다
        OidcIdTokenVerifier verifier = new OidcIdTokenVerifier(
                NimbusJwtDecoder.withJwkSetUri("http://localhost:1/.well-known/jwks.json").build(),
                Set.of(KAKAO_ISSUER),
                KAKAO_APP_KEY,
                "nickname",
                FIXED_CLOCK
        );
        // 형식이 정상인 토큰이어야 "공개 키를 가져오는 단계"까지 간다
        String idToken = TEST_ID_TOKEN_SIGNER.sign(kakaoClaims.build());

        // when & then
        assertFailsWith(verifier, idToken, AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE);
    }

    private static void assertFailsWith(OidcIdTokenVerifier verifier, String idToken, AuthErrorCode errorCode) {
        assertThatThrownBy(() -> verifier.verify(idToken))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorReason()).isEqualTo(errorCode)
                );
    }
}
