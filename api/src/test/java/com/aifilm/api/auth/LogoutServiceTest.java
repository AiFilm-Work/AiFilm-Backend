package com.aifilm.api.auth;

import static org.mockito.BDDMockito.then;

import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.auth.RevokedReason;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class LogoutServiceTest {

    private static final String REFRESH_TOKEN = "kq3V0b2xf8mZcJ1pQx7RtYw2nL5aB9cD";
    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime FIXED_TIME = LocalDateTime.parse("2026-12-20T01:34:00");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_TIME.atZone(ZONE_ID).toInstant(), ZONE_ID);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private LogoutService logoutService;

    @BeforeEach
    void setUp() {
        logoutService = new LogoutService(refreshTokenRepository, FIXED_CLOCK);
    }

    @Test
    void 로그아웃하면_원문이_아닌_해시로_찾아_현재_시각으로_폐기한다() {
        // when
        logoutService.logout(REFRESH_TOKEN);

        // then
        String tokenHash = RefreshTokenHasher.hash(REFRESH_TOKEN);
        then(refreshTokenRepository).should().revokeByTokenHash(tokenHash, FIXED_TIME, RevokedReason.LOGGED_OUT);
    }
}
