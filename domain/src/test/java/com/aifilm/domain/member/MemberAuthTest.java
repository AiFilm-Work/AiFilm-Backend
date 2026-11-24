package com.aifilm.domain.member;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MemberAuthTest {

    @Test
    void 회원_ID가_null이면_MemberAuth를_만들_수_없다() {
        // when & then
        assertThatThrownBy(() -> MemberAuth.connect(null, AuthProvider.KAKAO, "kakao_user_12345"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 인증_제공자가_null이면_MemberAuth를_만들_수_없다() {
        // when & then
        assertThatThrownBy(() -> MemberAuth.connect(1L, null, "kakao_user_12345"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void 인증_제공자의_사용자_ID가_비어있으면_MemberAuth를_만들_수_없다(String providerUserId) {
        // when & then
        assertThatThrownBy(() -> MemberAuth.connect(1L, AuthProvider.KAKAO, providerUserId))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
