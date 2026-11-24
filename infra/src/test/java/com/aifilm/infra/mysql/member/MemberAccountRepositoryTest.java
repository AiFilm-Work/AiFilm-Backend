package com.aifilm.infra.mysql.member;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import com.aifilm.infra.support.RepositoryTest;
import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@RepositoryTest
@Import(MemberAccountRepositoryImpl.class)
class MemberAccountRepositoryTest {

    private static final String NICKNAME = "nickname123";

    @Autowired
    private MemberAccountRepository memberAccountRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void 같은_닉네임으로_두_회원을_저장할_수_없다() {
        // given
        memberAccountRepository.save(MemberAccount.join(NICKNAME, null));
        entityManager.flush();

        // when & then
        assertThatThrownBy(() -> {
            memberAccountRepository.save(MemberAccount.join(NICKNAME, null));
            entityManager.flush();
        })
                .rootCause()
                .isInstanceOf(SQLIntegrityConstraintViolationException.class)
                .hasMessageContaining("uk_member_account_nickname");
    }

}
