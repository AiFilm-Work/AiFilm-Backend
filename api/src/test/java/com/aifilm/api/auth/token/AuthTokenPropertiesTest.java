package com.aifilm.api.auth.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AuthTokenPropertiesTest {

    private static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(30);
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void 서명_키가_비어_있으면_토큰_설정_바인딩에_실패한다(String accessTokenSigningKey) {
        // when & then
        assertThatThrownBy(
                () -> new AuthTokenProperties(accessTokenSigningKey, ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL)
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 서명_키가_32바이트보다_짧으면_토큰_설정_바인딩에_실패한다() {
        // given
        String wrongAccessTokenSigningKey = "w".repeat(31);

        // when & then
        assertThatThrownBy(
                () -> new AuthTokenProperties(wrongAccessTokenSigningKey, ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL)
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 서명_키가_32바이트면_토큰_설정을_바인딩할_수_있다() {
        // given
        String correctAccessTokenSigningKey = "c".repeat(32);

        // when & then
        assertThatCode(() -> new AuthTokenProperties(correctAccessTokenSigningKey, ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL))
                .doesNotThrowAnyException();
    }

    @Test
    void AuthTokenProperties_설정객체를_toString_메서드로_문자열로_바꿔도_서명_키가_드러나지_않는다() {
        // given
        String accessTokenSigningKey = "c".repeat(32);
        AuthTokenProperties authTokenProperties = new AuthTokenProperties(accessTokenSigningKey, ACCESS_TOKEN_TTL,
                REFRESH_TOKEN_TTL);

        // when
        String authTokenPropertiesToString = authTokenProperties.toString();

        // then
        assertThat(authTokenPropertiesToString).doesNotContain(accessTokenSigningKey);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void accessToken_유효기간이_0_이하면_토큰_설정_바인딩에_실패한다(long minute) {
        // given
        String accessTokenSigningKey = "c".repeat(32);
        Duration wrongTokenTtl = Duration.ofMinutes(minute);

        // when & then
        assertThatThrownBy(
                () -> new AuthTokenProperties(accessTokenSigningKey, wrongTokenTtl, REFRESH_TOKEN_TTL)
        ).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void refreshToken_유효기간이_0_이하면_토큰_설정_바인딩에_실패한다(long minute) {
        // given
        String accessTokenSigningKey = "c".repeat(32);
        Duration wrongTokenTtl = Duration.ofMinutes(minute);

        // when & then
        assertThatThrownBy(
                () -> new AuthTokenProperties(accessTokenSigningKey, ACCESS_TOKEN_TTL, wrongTokenTtl)
        ).isInstanceOf(IllegalStateException.class);
    }
}
