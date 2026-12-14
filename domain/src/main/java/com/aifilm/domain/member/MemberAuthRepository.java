package com.aifilm.domain.member;

import java.util.Optional;

public interface MemberAuthRepository {

    // 같은 로그인 방식과 사용자 ID가 이미 있으면 UNIQUE 위반으로 실패한다
    MemberAuth save(MemberAuth memberAuth);

    Optional<MemberAuth> findByProviderAndProviderUserId(AuthProvider provider, String providerUserId);
}
