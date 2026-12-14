package com.aifilm.domain.member;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MemberAccountTest {

    private static final String PROFILE_IMAGE_URL = "https://picsum.photos/id/237/200/300";

    @Test
    void 새_회원은_nickname이_NULL이고_MEMBER_권한과_ACTIVE_상태로_가입한다() {
        // when
        MemberAccount member = MemberAccount.join(PROFILE_IMAGE_URL);

        // then
        assertThat(member.getNickname()).isNull();
        assertThat(member.getProfileImageUrl()).isEqualTo(PROFILE_IMAGE_URL);
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(member.getRole()).isEqualTo(MemberRole.MEMBER);
        assertThat(member.getWithdrawnAt()).isNull();
    }

}
