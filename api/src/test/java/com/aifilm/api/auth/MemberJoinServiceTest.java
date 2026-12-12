package com.aifilm.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.aifilm.domain.auth.SocialUser;
import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import com.aifilm.domain.member.MemberAuth;
import com.aifilm.domain.member.MemberAuthRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MemberJoinServiceTest {

    private static final String PROFILE_IMAGE_URL = "https://placehold.co/150x150";
    private static final String PROVIDER_USER_ID = "profile-user-id-123";
    private static final SocialUser SOCIAL_USER = new SocialUser(PROVIDER_USER_ID, "홍길동", PROFILE_IMAGE_URL);
    private static final Long MEMBER_ID = 1L;

    @Mock
    private MemberAccountRepository memberAccountRepository;
    @Mock
    private MemberAuthRepository memberAuthRepository;
    @InjectMocks
    private MemberJoinService memberJoinService;

    @Test
    void 회원가입_시_프로필사진은_저장되고_닉네임은_null로_저장된다() {
        // given
        MemberAccount memberAccount = MemberAccount.join(PROFILE_IMAGE_URL);
        ReflectionTestUtils.setField(memberAccount, "id", MEMBER_ID);

        given(memberAccountRepository.save(any(MemberAccount.class)))
                .willReturn(memberAccount);

        // when
        memberJoinService.join(AuthProvider.KAKAO, SOCIAL_USER);

        // then
        ArgumentCaptor<MemberAccount> captor = ArgumentCaptor.forClass(MemberAccount.class);
        then(memberAccountRepository).should().save(captor.capture());

        assertThat(captor.getValue().getProfileImageUrl()).isEqualTo(PROFILE_IMAGE_URL);
        assertThat(captor.getValue().getNickname()).isNull();
    }

    @Test
    void 회원가입하면_저장한_회원의_ID로_로그인_수단을_연결한다() {
        // given
        MemberAccount memberAccount = MemberAccount.join(PROFILE_IMAGE_URL);
        ReflectionTestUtils.setField(memberAccount, "id", MEMBER_ID);

        given(memberAccountRepository.save(any(MemberAccount.class)))
                .willReturn(memberAccount);

        // when
        memberJoinService.join(AuthProvider.KAKAO, SOCIAL_USER);

        // then
        ArgumentCaptor<MemberAuth> captor = ArgumentCaptor.forClass(MemberAuth.class);
        then(memberAuthRepository).should().save(captor.capture());

        assertThat(captor.getValue().getMemberId()).isEqualTo(memberAccount.getId());
        assertThat(captor.getValue().getProvider()).isEqualTo(AuthProvider.KAKAO);
        assertThat(captor.getValue().getProviderUserId()).isEqualTo(PROVIDER_USER_ID);
    }

    @Test
    void 로그인_수단은_있는데_연결된_회원이_없으면_실패한다() {
        // given
        MemberAuth memberAuth = MemberAuth.connect(MEMBER_ID, AuthProvider.KAKAO, PROVIDER_USER_ID);
        given(memberAuthRepository.findByProviderAndProviderUserId(AuthProvider.KAKAO, PROVIDER_USER_ID))
                .willReturn(Optional.of(memberAuth));
        given(memberAccountRepository.findById(MEMBER_ID))
                .willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> {
            memberJoinService.findMemberAccountBySocialAccount(AuthProvider.KAKAO, PROVIDER_USER_ID);
        }).isInstanceOf(IllegalStateException.class);
    }
}
