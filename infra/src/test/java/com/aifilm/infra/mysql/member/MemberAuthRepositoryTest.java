package com.aifilm.infra.mysql.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAuth;
import com.aifilm.domain.member.MemberAuthRepository;
import com.aifilm.infra.support.RepositoryTest;
import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@RepositoryTest
@Import(MemberAuthRepositoryImpl.class)
class MemberAuthRepositoryTest {

    private static final String KAKAO_PROVIDER_USER_ID = "kakao_user_123";

    @Autowired
    private MemberAuthRepository memberAuthRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = entityManager.persistAndFlush(MemberAccount.join(null)).getId();
    }

    @Test
    void 인증_제공자와_인증_제공자의_사용자_ID로_해당_회원의_MemberAuth를_찾을_수_있다() {
        // given
        MemberAuth memberAuth = MemberAuth.connect(memberId, AuthProvider.KAKAO, KAKAO_PROVIDER_USER_ID);
        memberAuthRepository.save(memberAuth);

        entityManager.flush();
        entityManager.clear();

        // when
        MemberAuth foundMemberAuth = memberAuthRepository.findByProviderAndProviderUserId(AuthProvider.KAKAO,
                        KAKAO_PROVIDER_USER_ID)
                .orElseThrow();

        // then
        assertThat(foundMemberAuth.getMemberId()).isEqualTo(memberId);
    }

    @Test
    void 인증_제공자가_다르면_인증_제공자_사용자_ID가_같아도_조회되지_않는다() {
        // given
        MemberAuth kakaoMemberAuth = MemberAuth.connect(memberId, AuthProvider.KAKAO, KAKAO_PROVIDER_USER_ID);
        memberAuthRepository.save(kakaoMemberAuth);

        entityManager.flush();
        entityManager.clear();

        // when & then
        assertThat(memberAuthRepository.findByProviderAndProviderUserId(AuthProvider.GOOGLE, KAKAO_PROVIDER_USER_ID))
                .isEmpty();
    }

    @Test
    void 인증_제공자가_다르면_같은_인증제공자_사용자_ID라도_저장할_수_있다() {
        // given
        final String providerUserId = "same_provider_user_id";

        Long otherMemberId = entityManager.persistAndFlush(MemberAccount.join(null)).getId();

        MemberAuth kakaoMemberAuth = MemberAuth.connect(memberId, AuthProvider.KAKAO, providerUserId);
        MemberAuth googleMemberAuth = MemberAuth.connect(otherMemberId, AuthProvider.GOOGLE, providerUserId);

        // when
        memberAuthRepository.save(kakaoMemberAuth);
        memberAuthRepository.save(googleMemberAuth);

        entityManager.flush();
        entityManager.clear();

        // then
        MemberAuth foundKakaoAuth = memberAuthRepository.findByProviderAndProviderUserId(AuthProvider.KAKAO,
                        providerUserId)
                .orElseThrow();

        MemberAuth foundGoogleAuth = memberAuthRepository.findByProviderAndProviderUserId(AuthProvider.GOOGLE,
                        providerUserId)
                .orElseThrow();

        assertThat(foundKakaoAuth.getMemberId()).isEqualTo(memberId);
        assertThat(foundGoogleAuth.getMemberId()).isEqualTo(otherMemberId);
    }

    @Test
    void 대소문자만_다른_인증_제공자_사용자_ID는_서로_다른_로그인_수단으로_저장하고_구분해서_찾을_수_있다() {
        // given
        // ID 토큰의 sub는 대소문자를 구분하는 값이라, 대소문자만 달라도 서로 다른 계정이다
        Long otherMemberId = entityManager.persistAndFlush(MemberAccount.join(null)).getId();

        memberAuthRepository.save(MemberAuth.connect(memberId, AuthProvider.GOOGLE, "google-user-abc"));
        memberAuthRepository.save(MemberAuth.connect(otherMemberId, AuthProvider.GOOGLE, "google-user-ABC"));

        entityManager.flush();
        entityManager.clear();

        // when
        MemberAuth foundMemberAuth = memberAuthRepository.findByProviderAndProviderUserId(AuthProvider.GOOGLE,
                "google-user-ABC").orElseThrow();

        // then
        assertThat(foundMemberAuth.getMemberId()).isEqualTo(otherMemberId);
    }

    @Test
    void 같은_인증_제공자와_인증_제공자_ID는_두_번_저장할_수_없다() {
        // given
        Long otherMemberId = entityManager.persistAndFlush(MemberAccount.join(null)).getId();

        memberAuthRepository.save(MemberAuth.connect(memberId, AuthProvider.KAKAO, KAKAO_PROVIDER_USER_ID));
        entityManager.flush();

        // when & then
        assertThatThrownBy(() -> {
            memberAuthRepository.save(MemberAuth.connect(otherMemberId, AuthProvider.KAKAO, KAKAO_PROVIDER_USER_ID));
            entityManager.flush();
        })
                .rootCause()
                .isInstanceOf(SQLIntegrityConstraintViolationException.class)
                .hasMessageContaining("uk_member_auth_provider_user_id");
    }
}
