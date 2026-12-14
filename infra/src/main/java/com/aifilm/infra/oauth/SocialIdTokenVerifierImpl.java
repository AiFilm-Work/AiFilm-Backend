package com.aifilm.infra.oauth;

import com.aifilm.domain.auth.SocialIdTokenVerifier;
import com.aifilm.domain.auth.SocialUser;
import com.aifilm.domain.member.AuthProvider;
import lombok.RequiredArgsConstructor;

// 로그인 방식에 맞는 검증기로 넘긴다. switch 식이라 AuthProvider에 값이 추가되면 여기서 컴파일 에러가 난다.
@RequiredArgsConstructor
class SocialIdTokenVerifierImpl implements SocialIdTokenVerifier {

    private final OidcIdTokenVerifier kakaoVerifier;
    private final OidcIdTokenVerifier googleVerifier;

    @Override
    public SocialUser verify(AuthProvider provider, String idToken) {
        return switch (provider) {
            case KAKAO -> kakaoVerifier.verify(idToken);
            case GOOGLE -> googleVerifier.verify(idToken);
        };
    }
}
