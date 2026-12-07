package com.aifilm.infra.mysql.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aifilm.domain.auth.RefreshToken;
import com.aifilm.domain.auth.RefreshTokenRepository;
import com.aifilm.domain.member.MemberAccount;
import com.aifilm.infra.support.RepositoryTest;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@RepositoryTest
@Import(RefreshTokenRepositoryImpl.class)
class RefreshTokenRepositoryTest {

    private static final String REFRESH_TOKEN_HASH = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 31, 10, 0);

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = entityManager.persistAndFlush(MemberAccount.join("nickname123", null)).getId();
    }

    @Test
    void 같은_해시의_RefreshToken은_두_번_저장할_수_없다() {
        // given
        RefreshToken refreshToken1 = RefreshToken.issue(memberId, REFRESH_TOKEN_HASH, UUID.randomUUID().toString(),
                EXPIRES_AT);
        RefreshToken refreshToken2 = RefreshToken.issue(memberId, REFRESH_TOKEN_HASH, UUID.randomUUID().toString(),
                EXPIRES_AT);

        refreshTokenRepository.save(refreshToken1);
        entityManager.flush();

        // when & then
        assertThatThrownBy(() -> {
            refreshTokenRepository.save(refreshToken2);
            entityManager.flush();
        })
                .rootCause()
                .isInstanceOf(SQLIntegrityConstraintViolationException.class)
                .hasMessageContaining("uk_refresh_token_token_hash");
    }
}
