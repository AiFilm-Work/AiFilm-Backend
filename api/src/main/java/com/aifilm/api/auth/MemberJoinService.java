package com.aifilm.api.auth;

import com.aifilm.domain.auth.SocialUser;
import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import com.aifilm.domain.member.MemberAuth;
import com.aifilm.domain.member.MemberAuthRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 소셜 로그인 중 회원을 찾고 가입시키는 DB작업을 한다. AuthService가 이 빈을 거쳐 불러야 트랜잭션 프록시가 적용된다
@Service
@RequiredArgsConstructor
public class MemberJoinService {

    private final MemberAuthRepository memberAuthRepository;
    private final MemberAccountRepository memberAccountRepository;

    @Transactional(readOnly = true)
    public Optional<MemberAccount> findMemberAccountBySocialAccount(AuthProvider provider, String providerUserId) {
        Optional<MemberAuth> memberAuth = memberAuthRepository.findByProviderAndProviderUserId(provider,
                providerUserId);

        if (memberAuth.isEmpty()) {
            return Optional.empty();
        }

        MemberAccount memberAccount = memberAccountRepository.findById(memberAuth.get().getMemberId())
                .orElseThrow(() -> new IllegalStateException("로그인 수단은 존재하지만, 연결된 회원이 없습니다."));

        return Optional.of(memberAccount);
    }

    // 회원과 로그인 수단을 함께 저장한다. 같은 소셜 계정이 먼저 가입했으면 member_auth의 UNIQUE 위반으로 둘 다 롤백된다
    @Transactional
    public MemberAccount join(AuthProvider provider, SocialUser socialUser) {
        MemberAccount memberAccount = memberAccountRepository.save(MemberAccount.join(socialUser.profileImageUrl()));
        memberAuthRepository.save(MemberAuth.connect(memberAccount.getId(), provider, socialUser.providerUserId()));

        return memberAccount;
    }

}
