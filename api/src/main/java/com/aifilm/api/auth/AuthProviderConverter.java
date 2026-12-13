package com.aifilm.api.auth;

import com.aifilm.domain.member.AuthProvider;
import java.util.Locale;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

// URL의 로그인방식(kakao, google)문자열을 AuthProvider 타입으로 변환한다.
// 없는 값이면 예외가 나서 400(COMMON_400_1)으로 응답된다
@Component
public class AuthProviderConverter implements Converter<String, AuthProvider> {

    @Override
    public AuthProvider convert(String source) {
        return AuthProvider.valueOf(source.toUpperCase(Locale.ROOT));
    }
}
