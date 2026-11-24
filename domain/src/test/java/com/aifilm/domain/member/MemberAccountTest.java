package com.aifilm.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MemberAccountTest {

    private static final String PROFILE_IMAGE_URL = "https://picsum.photos/id/237/200/300";

    @Test
    void 새_회원은_MEMBER_권한과_ACTIVE_상태로_가입한다() {
        // when
        MemberAccount member = MemberAccount.join("nickname123", PROFILE_IMAGE_URL);

        // then
        assertThat(member.getNickname()).isEqualTo("nickname123");
        assertThat(member.getProfileImageUrl()).isEqualTo(PROFILE_IMAGE_URL);
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(member.getRole()).isEqualTo(MemberRole.MEMBER);
        assertThat(member.getWithdrawnAt()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void 닉네임이_비어_있으면_회원을_만들_수_없다(String blankNickName) {
        // when & then
        assertThatThrownBy(() -> MemberAccount.join(blankNickName, PROFILE_IMAGE_URL))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 닉네임은_50자까지_쓸_수_있고_초과하면_회원생성이_안된다() {
        // given
        String fiftyChars = "닉".repeat(50);
        String fiftyOneChars = "닉".repeat(51);

        // when & then
        assertThat(MemberAccount.join(fiftyChars, PROFILE_IMAGE_URL).getNickname())
                .hasSize(50);

        assertThatThrownBy(() -> MemberAccount.join(fiftyOneChars, PROFILE_IMAGE_URL))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
