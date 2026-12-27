package com.aifilm.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import com.aifilm.api.auth.dto.LoginResponse;
import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.api.auth.token.AuthTokenProperties;
import com.aifilm.api.auth.token.RefreshTokenIssuer;
import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import com.aifilm.domain.auth.SocialIdTokenVerifier;
import com.aifilm.domain.auth.SocialUser;
import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberRole;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String ID_TOKEN = "eyJraWQiOiJrYWthby1rZXkifQ.kakao-id-token.signature";
    private static final String PROFILE_IMAGE_URL = "https://kakao-profile-image.jpg";
    private static final SocialUser SOCIAL_USER = new SocialUser("kakao-user-id", "nickname123", PROFILE_IMAGE_URL);
    private static final AuthTokenProperties AUTH_TOKEN_PROPERTIES = new AuthTokenProperties(
            "test-access-token-signing-key-0123456789abcdef", Duration.ofMinutes(30), Duration.ofDays(30));
    private static final Long MEMBER_ID = 1L;
    private static final String ACCESS_TOKEN = "issued-access-token";
    private static final String REFRESH_TOKEN = "issued-refresh-token";

    @Mock
    private SocialIdTokenVerifier socialIdTokenVerifier;
    @Mock
    private MemberJoinService memberJoinService;
    @Mock
    private AccessTokenIssuer accessTokenIssuer;
    @Mock
    private RefreshTokenIssuer refreshTokenIssuer;

    private AuthService authService;
    private MemberAccount memberAccount;

    @BeforeEach
    void setUp() {
        authService = new AuthService(socialIdTokenVerifier, memberJoinService, accessTokenIssuer, refreshTokenIssuer,
                AUTH_TOKEN_PROPERTIES);
        memberAccount = MemberAccount.join(PROFILE_IMAGE_URL);
        ReflectionTestUtils.setField(memberAccount, "id", MEMBER_ID);
    }

    @Test
    void 처음_로그인_시_가입하고_새_회원으로_로그인한다() {
        // given
        given(socialIdTokenVerifier.verify(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(SOCIAL_USER);
        given(memberJoinService.findMemberAccountBySocialAccount(AuthProvider.KAKAO, SOCIAL_USER.providerUserId()))
                .willReturn(Optional.empty());
        given(memberJoinService.join(AuthProvider.KAKAO, SOCIAL_USER))
                .willReturn(memberAccount);
        stubTokenIssuers();

        // when
        LoginResponse loginResponse = authService.login(AuthProvider.KAKAO, ID_TOKEN);

        // then
        assertThat(loginResponse.isNewMember()).isTrue();
        assertThat(loginResponse.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(loginResponse.refreshToken()).isEqualTo(REFRESH_TOKEN);
    }

    @Test
    void 이미_가입한_회원이면_가입하지_않고_바로_로그인한다() {
        // given
        given(socialIdTokenVerifier.verify(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(SOCIAL_USER);
        given(memberJoinService.findMemberAccountBySocialAccount(AuthProvider.KAKAO, SOCIAL_USER.providerUserId()))
                .willReturn(Optional.of(memberAccount));
        stubTokenIssuers();

        // when
        LoginResponse loginResponse = authService.login(AuthProvider.KAKAO, ID_TOKEN);

        // then
        then(memberJoinService).should(never()).join(any(), any());
        assertThat(loginResponse.isNewMember()).isFalse();
        assertThat(loginResponse.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(loginResponse.refreshToken()).isEqualTo(REFRESH_TOKEN);
    }

    @Test
    void 토큰_유효시간을_초_단위로_응답한다() {
        // given
        given(socialIdTokenVerifier.verify(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(SOCIAL_USER);
        given(memberJoinService.findMemberAccountBySocialAccount(AuthProvider.KAKAO, SOCIAL_USER.providerUserId()))
                .willReturn(Optional.of(memberAccount));
        stubTokenIssuers();

        // when
        LoginResponse loginResponse = authService.login(AuthProvider.KAKAO, ID_TOKEN);

        // then
        assertThat(loginResponse.accessTokenExpiresIn()).isEqualTo(1_800); // 30분
        assertThat(loginResponse.refreshTokenExpiresIn()).isEqualTo(2_592_000); // 30일
    }

    @Test
    void 동시_가입에서_늦은_요청은_먼저_가입된_회원으로_로그인한다() {
        // given
        given(socialIdTokenVerifier.verify(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(SOCIAL_USER);
        // 늦은 요청의 흐름을 흉내 낸다: 처음엔 회원이 없어 가입하지만, 먼저 온 요청이 같은 소셜계정을 이미 저장했으므로
        // member_auth의 UNIQUE 위반으로 저장에 실패하고, 다시 찾으면 먼저 가입된 회원이 있다.
        given(memberJoinService.findMemberAccountBySocialAccount(AuthProvider.KAKAO, SOCIAL_USER.providerUserId()))
                .willReturn(Optional.empty())
                .willReturn(Optional.of(memberAccount));
        given(memberJoinService.join(AuthProvider.KAKAO, SOCIAL_USER))
                .willThrow(new DataIntegrityViolationException("uk_member_auth_provider_user_id"));
        stubTokenIssuers();

        // when
        LoginResponse loginResponse = authService.login(AuthProvider.KAKAO, ID_TOKEN);

        // then
        then(memberJoinService).should(times(2))
                .findMemberAccountBySocialAccount(AuthProvider.KAKAO, SOCIAL_USER.providerUserId());

        assertThat(loginResponse.isNewMember()).isFalse();
        assertThat(loginResponse.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(loginResponse.refreshToken()).isEqualTo(REFRESH_TOKEN);
    }

    @Test
    void ID_토큰_검증에_실패하면_회원을_찾거나_가입하지_않는다() {
        // given
        BusinessException invalidTokenException = new BusinessException(AuthErrorCode.INVALID_SOCIAL_ID_TOKEN);
        given(socialIdTokenVerifier.verify(AuthProvider.KAKAO, ID_TOKEN))
                .willThrow(invalidTokenException);

        // when & then
        assertThatThrownBy(() -> authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .isSameAs(invalidTokenException);
        then(memberJoinService).shouldHaveNoInteractions();
    }

    private void stubTokenIssuers() {
        given(accessTokenIssuer.issue(MEMBER_ID, MemberRole.MEMBER)).willReturn(ACCESS_TOKEN);
        given(refreshTokenIssuer.issue(MEMBER_ID)).willReturn(REFRESH_TOKEN);
    }
}
