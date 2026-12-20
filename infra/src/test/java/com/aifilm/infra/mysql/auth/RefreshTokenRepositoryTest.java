package com.aifilm.infra.mysql.auth;

import static org.assertj.core.api.Assertions.assertThat;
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
    private static final LocalDateTime FIRST_REVOKED_AT = LocalDateTime.of(2026, 12, 20, 10, 0);
    private static final LocalDateTime SECOND_REVOKED_AT = LocalDateTime.of(2026, 12, 20, 11, 0);


    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = entityManager.persistAndFlush(MemberAccount.join(null)).getId();
    }

    @Test
    void 같은_해시의_RefreshToken은_두_번_저장할_수_없다() {
        // given
        RefreshToken refreshToken1 = RefreshToken.issue(memberId, REFRESH_TOKEN_HASH, randomUUID(), EXPIRES_AT);
        RefreshToken refreshToken2 = RefreshToken.issue(memberId, REFRESH_TOKEN_HASH, randomUUID(), EXPIRES_AT);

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

    @Test
    void 폐기되지_않은_리프레시_토큰을_폐기하면_폐기_시각이_기록된다() {
        // given
        RefreshToken refreshToken = RefreshToken.issue(memberId, REFRESH_TOKEN_HASH, randomUUID(), EXPIRES_AT);
        refreshTokenRepository.save(refreshToken);
        entityManager.flush();
        entityManager.clear();

        // when
        refreshTokenRepository.revokeByTokenHash(REFRESH_TOKEN_HASH, FIRST_REVOKED_AT);

        // then
        RefreshToken foundToken = entityManager.find(RefreshToken.class, refreshToken.getId());

        assertThat(foundToken).isNotNull();
        assertThat(foundToken.getRevokedAt()).isEqualTo(FIRST_REVOKED_AT);
    }

    @Test
    void 이미_폐기된_토큰을_다시_폐기해도_처음_폐기_시각이_유지된다() {
        // given
        RefreshToken refreshToken = RefreshToken.issue(memberId, REFRESH_TOKEN_HASH, randomUUID(), EXPIRES_AT);
        refreshTokenRepository.save(refreshToken);
        entityManager.flush();

        // when
        refreshTokenRepository.revokeByTokenHash(refreshToken.getTokenHash(), FIRST_REVOKED_AT);
        entityManager.flush();
        entityManager.clear();

        refreshTokenRepository.revokeByTokenHash(refreshToken.getTokenHash(), SECOND_REVOKED_AT);

        // then
        RefreshToken foundToken = entityManager.find(RefreshToken.class, refreshToken.getId());

        assertThat(foundToken).isNotNull();
        assertThat(foundToken.getRevokedAt()).isEqualTo(FIRST_REVOKED_AT);
    }

    private String randomUUID() {
        return UUID.randomUUID().toString();
    }
}
