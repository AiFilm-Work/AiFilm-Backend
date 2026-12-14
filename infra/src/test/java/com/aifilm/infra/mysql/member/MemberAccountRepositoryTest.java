package com.aifilm.infra.mysql.member;

import static org.assertj.core.api.Assertions.assertThatNoException;

import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import com.aifilm.infra.support.RepositoryTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@RepositoryTest
@Import(MemberAccountRepositoryImpl.class)
class MemberAccountRepositoryTest {

    @Autowired
    private MemberAccountRepository memberAccountRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void 닉네임을_정하지_않은_회원을_여러_명_저장할_수_있다() {
        // given
        MemberAccount memberAccount1 = MemberAccount.join("https://example.com/profiles/member-1.png");
        MemberAccount memberAccount2 = MemberAccount.join("https://example.com/profiles/member-2.png");

        // when & then
        assertThatNoException().isThrownBy(() -> {
            memberAccountRepository.save(memberAccount1);
            memberAccountRepository.save(memberAccount2);
            entityManager.flush();
        });
    }

}
