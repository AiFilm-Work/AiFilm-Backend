package com.aifilm.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TokenRefreshServiceTest {

    private static final String RAW_REFRESH_TOKEN = "kq3V0b2xf8mZcJ1pQx7RtYw2nL5aB9cDeF4gH6jK8mN";
    private static final String NEW_REFRESH_TOKEN = "issued-refresh-token";
    private static final String NEW_ACCESS_TOKEN = "issued-access-token";

    @Mock
    private RefreshTokenRotator refreshTokenRotator;

    @InjectMocks
    private TokenRefreshService tokenRefreshService;

    @Test
    void 재발급에_성공하면_새_토큰을_그대로_반환한다() {
        // given
        TokenRefreshResponse rotatedResponse = new TokenRefreshResponse(NEW_ACCESS_TOKEN, 1_800L,
                NEW_REFRESH_TOKEN, 2_592_000L);
        given(refreshTokenRotator.rotate(RAW_REFRESH_TOKEN)).willReturn(Optional.of(rotatedResponse));

        // when
        TokenRefreshResponse response = tokenRefreshService.refreshTokens(RAW_REFRESH_TOKEN);

        // then
        assertThat(response).isSameAs(rotatedResponse);
    }

    @Test
    void 재발급할_수_없는_Refresh_Token이면_실패한다() {
        // given
        given(refreshTokenRotator.rotate(RAW_REFRESH_TOKEN)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> tokenRefreshService.refreshTokens(RAW_REFRESH_TOKEN))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorReason()).isEqualTo(AuthErrorCode.INVALID_REFRESH_TOKEN)
                );
    }
}
