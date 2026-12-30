package com.aifilm.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.api.auth.token.AuthTokenProperties;
import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.api.auth.token.RefreshTokenIssuer;
import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.auth.RevokedReason;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import com.aifilm.domain.member.MemberRole;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RefreshTokenRotatorTest {
    // 2026-12-23 01:08 (KST)
    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 1, 8);
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW.atZone(ZONE_ID).toInstant(), ZONE_ID);
    private static final String RAW_REFRESH_TOKEN = "kq3V0b2xf8mZcJ1pQx7RtYw2nL5aB9cDeF4gH6jK8mN";
    private static final String TOKEN_HASH = RefreshTokenHasher.hash(RAW_REFRESH_TOKEN);
    private static final Long MEMBER_ID = 1L;
    private static final String NEW_ACCESS_TOKEN = "issued-access-token";
    private static final String NEW_REFRESH_TOKEN = "issued-refresh-token";
    private static final String LOGIN_SESSION_ID = "4f1c2a8e-7b3d-4e9a-9c5f-2d8b6a1e0f37";
    private static final AuthTokenProperties AUTH_TOKEN_PROPERTIES = new AuthTokenProperties(
            "test-access-token-signing-key-0123456789abcdef", Duration.ofMinutes(30), Duration.ofDays(30));

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private MemberAccountRepository memberAccountRepository;
    @Mock
    private AccessTokenIssuer accessTokenIssuer;
    @Mock
    private RefreshTokenIssuer refreshTokenIssuer;

    private RefreshTokenRotator refreshTokenRotator;
    private MemberAccount memberAccount;

    @BeforeEach
    void setUp() {
        refreshTokenRotator = new RefreshTokenRotator(refreshTokenRepository, memberAccountRepository,
                accessTokenIssuer, refreshTokenIssuer, AUTH_TOKEN_PROPERTIES, FIXED_CLOCK);

        memberAccount = MemberAccount.join(null);
        ReflectionTestUtils.setField(memberAccount, "id", MEMBER_ID);
    }

    @Test
    void 만료되지_않고_폐기되지_않은_Refresh_Token으로_재발급하면_같은_로그인_세션으로_새_토큰을_발급한다() {
        // given
        RefreshToken refreshToken = RefreshToken.issue(MEMBER_ID, TOKEN_HASH, LOGIN_SESSION_ID, NOW.plusDays(30));
        given(refreshTokenRepository.revokeIfValidByTokenHash(TOKEN_HASH, NOW, RevokedReason.ROTATED)).willReturn(true);
        given(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).willReturn(Optional.of(refreshToken));
        given(memberAccountRepository.findById(MEMBER_ID)).willReturn(Optional.of(memberAccount));
        given(accessTokenIssuer.issue(MEMBER_ID, MemberRole.MEMBER)).willReturn(NEW_ACCESS_TOKEN);
        given(refreshTokenIssuer.issueInSession(MEMBER_ID, LOGIN_SESSION_ID)).willReturn(NEW_REFRESH_TOKEN);

        // when
        Optional<TokenRefreshResponse> response = refreshTokenRotator.rotate(RAW_REFRESH_TOKEN);

        // then
        assertThat(response).isNotEmpty();
        assertThat(response.get().accessToken()).isEqualTo(NEW_ACCESS_TOKEN);
        assertThat(response.get().accessTokenExpiresIn()).isEqualTo(1800);
        assertThat(response.get().refreshToken()).isEqualTo(NEW_REFRESH_TOKEN);
        assertThat(response.get().refreshTokenExpiresIn()).isEqualTo(2_592_000);
    }

    @Test
    void 없는_Refresh_Token으로_재발급하면_빈_결과를_반환한다() {
        // given
        given(refreshTokenRepository.revokeIfValidByTokenHash(TOKEN_HASH, NOW, RevokedReason.ROTATED))
                .willReturn(false);
        given(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).willReturn(Optional.empty());

        // when & then
        assertThat(refreshTokenRotator.rotate(RAW_REFRESH_TOKEN)).isEmpty();
        then(refreshTokenRepository).should(never()).revokeAllByLoginSessionId(any(), any(), any());
        then(memberAccountRepository).shouldHaveNoInteractions();
        then(accessTokenIssuer).shouldHaveNoInteractions();
        then(refreshTokenIssuer).shouldHaveNoInteractions();
    }

    @Test
    void 폐기되지_않고_만료된_Refresh_Token으로_재발급하면_같은_로그인세션의_다른_토큰들은_폐기하지_않고_빈_결과를_반환한다() {
        // given
        RefreshToken expiredToken = RefreshToken.issue(MEMBER_ID, TOKEN_HASH, LOGIN_SESSION_ID, NOW.minusDays(1));
        given(refreshTokenRepository.revokeIfValidByTokenHash(TOKEN_HASH, NOW, RevokedReason.ROTATED))
                .willReturn(false);
        given(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).willReturn(Optional.of(expiredToken));

        // when & then
        assertThat(refreshTokenRotator.rotate(RAW_REFRESH_TOKEN)).isEmpty();
        then(refreshTokenRepository).should(never()).revokeAllByLoginSessionId(any(), any(), any());
        then(memberAccountRepository).shouldHaveNoInteractions();
        then(accessTokenIssuer).shouldHaveNoInteractions();
        then(refreshTokenIssuer).shouldHaveNoInteractions();
    }

    @Test
    void 이미_폐기된_Refresh_Token으로_재발급하면_같은_로그인_세션의_토큰을_모두_폐기하고_빈_결과를_반환한다() {
        // given
        RefreshToken revokedToken = RefreshToken.issue(MEMBER_ID, TOKEN_HASH, LOGIN_SESSION_ID, NOW.plusDays(30));
        ReflectionTestUtils.setField(revokedToken, "revokedAt", NOW.minusHours(1));

        given(refreshTokenRepository.revokeIfValidByTokenHash(TOKEN_HASH, NOW, RevokedReason.ROTATED))
                .willReturn(false);
        given(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).willReturn(Optional.of(revokedToken));

        // when & then
        assertThat(refreshTokenRotator.rotate(RAW_REFRESH_TOKEN)).isEmpty();
        then(refreshTokenRepository).should()
                .revokeAllByLoginSessionId(LOGIN_SESSION_ID, NOW, RevokedReason.REUSE_DETECTED);
        then(memberAccountRepository).shouldHaveNoInteractions();
        then(accessTokenIssuer).shouldHaveNoInteractions();
        then(refreshTokenIssuer).shouldHaveNoInteractions();
    }

    @Test
    void 폐기되고_만료된_Refresh_Token으로_재발급해도_재사용으로_보고_세션을_폐기하고_빈_결과를_반환한다() {
        // given
        RefreshToken revokedExpiredToken = RefreshToken.issue(MEMBER_ID, TOKEN_HASH, LOGIN_SESSION_ID,
                NOW.minusDays(1));
        ReflectionTestUtils.setField(revokedExpiredToken, "revokedAt", NOW.minusHours(1));

        given(refreshTokenRepository.revokeIfValidByTokenHash(TOKEN_HASH, NOW, RevokedReason.ROTATED))
                .willReturn(false);
        given(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).willReturn(Optional.of(revokedExpiredToken));

        // when & then
        assertThat(refreshTokenRotator.rotate(RAW_REFRESH_TOKEN)).isEmpty();
        then(refreshTokenRepository).should()
                .revokeAllByLoginSessionId(LOGIN_SESSION_ID, NOW, RevokedReason.REUSE_DETECTED);
        then(memberAccountRepository).shouldHaveNoInteractions();
        then(accessTokenIssuer).shouldHaveNoInteractions();
        then(refreshTokenIssuer).shouldHaveNoInteractions();
    }
}
