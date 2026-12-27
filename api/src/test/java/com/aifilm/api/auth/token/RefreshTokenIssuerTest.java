package com.aifilm.api.auth.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefreshTokenIssuerTest {

    // 2026-12-01 10:00 (KST)
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"),
            ZoneId.of("Asia/Seoul"));
    private static final AuthTokenProperties PROPERTIES = new AuthTokenProperties(
            "access-token-test-signing-key-0123456789", Duration.ofMinutes(30), Duration.ofDays(30));
    private static final Long MEMBER_ID = 1L;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenIssuer refreshTokenIssuer;

    private final ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);

    @BeforeEach
    void setUp() {
        refreshTokenIssuer = new RefreshTokenIssuer(refreshTokenRepository, PROPERTIES, FIXED_CLOCK);
    }

    @Test
    void Refresh_Token_원문은_URL에_안전한_43자_문자열이다() {
        // when
        String rawToken = refreshTokenIssuer.issue(MEMBER_ID);

        // then
        // 32바이트를 패딩 없는 Base64URL로 쓰면 43자이고, URL에서 문제가 되는 +, /, = 가 없다
        assertThat(rawToken).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void Refresh_Token_원문은_저장하지_않고_SHA_256_해시만_저장한다() {
        // when
        String rawToken = refreshTokenIssuer.issue(MEMBER_ID);

        // then
        then(refreshTokenRepository).should(times(1)).save(captor.capture());
        assertThat(captor.getValue().getTokenHash())
                .isNotEqualTo(rawToken)
                .isEqualTo(RefreshTokenHasher.hash(rawToken));
    }

    @Test
    void Refresh_Token은_30일_뒤에_만료된다() {
        // when
        refreshTokenIssuer.issue(MEMBER_ID);

        // then
        then(refreshTokenRepository).should(times(1)).save(captor.capture());
        // 고정 시계는 2026-12-01 10:00 (KST)이고, 발급기는 그 시각에 30일을 더한다.
        assertThat(captor.getValue().getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 12, 31, 10, 0));

    }

    @Test
    void 같은_회원에게_Refresh_Token을_두_번_발급하면_토큰과_로그인_세션이_다르다() {
        // when
        String firstToken = refreshTokenIssuer.issue(MEMBER_ID);
        String secondToken = refreshTokenIssuer.issue(MEMBER_ID);

        // then
        assertThat(firstToken).isNotEqualTo(secondToken);

        then(refreshTokenRepository).should(times(2)).save(captor.capture());
        List<RefreshToken> savedRefreshTokens = captor.getAllValues();

        assertThat(savedRefreshTokens.get(0).getLoginSessionId())
                .isNotEqualTo(savedRefreshTokens.get(1).getLoginSessionId());
    }

    @Test
    void 기존_로그인_세션_ID로_발급하면_그_세션_ID를_그대로_쓴다() {
        // given
        String loginSessionId = "4f1c2a8e-7b3d-4e9a-9c5f-2d8b6a1e0f37";

        // when
        refreshTokenIssuer.issueInSession(MEMBER_ID, loginSessionId);

        // then
        then(refreshTokenRepository).should(times(1)).save(captor.capture());
        assertThat(captor.getValue().getLoginSessionId()).isEqualTo(loginSessionId);
    }
}
