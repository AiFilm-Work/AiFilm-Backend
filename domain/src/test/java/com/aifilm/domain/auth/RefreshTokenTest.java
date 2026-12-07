package com.aifilm.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RefreshTokenTest {

    // "abc"의 SHA-256 값.
    private static final String TOKEN_HASH = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private static final String LOGIN_SESSION_ID = "3b241101-e2bb-4255-8caf-4136c566a962";
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 31, 10, 0);

    @Test
    void 새_RefreshToken은_폐기되지_않은_상태로_발급된다() {
        // when
        RefreshToken refreshToken = RefreshToken.issue(1L, TOKEN_HASH, LOGIN_SESSION_ID, EXPIRES_AT);

        // then
        assertThat(refreshToken.getRevokedAt()).isNull();
    }

    @Test
    void 회원_ID가_null이면_RefreshToken을_발급할_수_없다() {

        // when & then
        assertThatThrownBy(
                () -> RefreshToken.issue(null, TOKEN_HASH, LOGIN_SESSION_ID, EXPIRES_AT)
        ).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 63, 65})
    void 토큰_해시가_64자가_아니면_RefreshToken을_발급할_수_없다(int hashLength) {
        // given
        String wrongLengthHash = "t".repeat(hashLength);

        // when & then
        assertThatThrownBy(() -> RefreshToken.issue(1L, wrongLengthHash, LOGIN_SESSION_ID, EXPIRES_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
