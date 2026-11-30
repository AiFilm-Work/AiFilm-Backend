package com.aifilm.domain.auth;

import com.aifilm.domain.member.AuthProvider;

// 클라이언트가 보낸 인증제공자(카카오/구글)의 ID 토큰을 검증하고 사용자 정보를 꺼낸다.
public interface SocialIdTokenVerifier {

    SocialUser verify(AuthProvider provider, String idToken);

}
