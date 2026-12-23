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
        saveToken(REFRESH_TOKEN_HASH, randomUUID());

        // when & then
        assertThatThrownBy(() -> saveToken(REFRESH_TOKEN_HASH, randomUUID()))
                .rootCause()
                .isInstanceOf(SQLIntegrityConstraintViolationException.class)
                .hasMessageContaining("uk_refresh_token_token_hash");
    }

    @Test
    void 폐기되지_않은_리프레시_토큰을_폐기하면_폐기_시각이_기록된다() {
        // given
        RefreshToken refreshToken = saveToken(REFRESH_TOKEN_HASH, randomUUID());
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
        RefreshToken refreshToken = saveToken(REFRESH_TOKEN_HASH, randomUUID());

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

    @Test
    void 폐기도_만료도_안_된_토큰의_해시로_조건부_폐기하면_그_토큰만_폐기되고_true를_반환한다() {
        // given
        LocalDateTime now = EXPIRES_AT.minusDays(10);
        RefreshToken refreshToken = saveToken(REFRESH_TOKEN_HASH, randomUUID());
        RefreshToken otherRefreshToken = saveToken("a".repeat(64), randomUUID());

        // when
        boolean revokedNow = refreshTokenRepository.revokeIfValidByTokenHash(REFRESH_TOKEN_HASH, now);

        // then
        entityManager.clear();
        RefreshToken foundToken = entityManager.find(RefreshToken.class, refreshToken.getId());
        RefreshToken foundOtherToken = entityManager.find(RefreshToken.class, otherRefreshToken.getId());

        assertThat(foundToken).isNotNull();
        assertThat(foundToken.getRevokedAt()).isEqualTo(now);
        assertThat(revokedNow).isTrue();

        assertThat(foundOtherToken).isNotNull();
        assertThat(foundOtherToken.getRevokedAt()).isNull();
    }

    @Test
    void 이미_폐기된_토큰의_해시로_조건부_폐기하면_다시_폐기하지_않고_false를_반환한다() {
        // given
        RefreshToken revokedToken = saveToken(REFRESH_TOKEN_HASH, randomUUID());

        refreshTokenRepository.revokeByTokenHash(REFRESH_TOKEN_HASH, FIRST_REVOKED_AT);

        // when
        boolean revokedAgain = refreshTokenRepository.revokeIfValidByTokenHash(REFRESH_TOKEN_HASH,
                SECOND_REVOKED_AT);

        // then
        entityManager.clear();
        RefreshToken foundToken = entityManager.find(RefreshToken.class, revokedToken.getId());

        assertThat(revokedAgain).isFalse();
        assertThat(foundToken).isNotNull();
        assertThat(foundToken.getRevokedAt()).isEqualTo(FIRST_REVOKED_AT);
    }

    @Test
    void 정확히_만료시각이_된_토큰으로_조건부_폐기하면_폐기하지_않고_false를_반환한다() {
        // given
        RefreshToken refreshToken = saveToken(REFRESH_TOKEN_HASH, randomUUID());

        // when
        boolean revoked = refreshTokenRepository.revokeIfValidByTokenHash(REFRESH_TOKEN_HASH, EXPIRES_AT);

        // then
        entityManager.clear();
        RefreshToken foundToken = entityManager.find(RefreshToken.class, refreshToken.getId());

        assertThat(revoked).isFalse();
        assertThat(foundToken).isNotNull();
        assertThat(foundToken.getRevokedAt()).isNull();
    }

    @Test
    void 만료_1초전인_토큰으로_조건부_폐기하면_폐기하고_true를_반환한다() {
        // given
        RefreshToken refreshToken = saveToken(REFRESH_TOKEN_HASH, randomUUID());

        // when
        boolean revoked = refreshTokenRepository.revokeIfValidByTokenHash(REFRESH_TOKEN_HASH,
                EXPIRES_AT.minusSeconds(1));

        // then
        entityManager.clear();
        RefreshToken foundToken = entityManager.find(RefreshToken.class, refreshToken.getId());

        assertThat(revoked).isTrue();
        assertThat(foundToken).isNotNull();
        assertThat(foundToken.getRevokedAt()).isEqualTo(EXPIRES_AT.minusSeconds(1));
    }

    @Test
    void 같은_로그인_세션의_폐기되지_않은_토큰만_폐기하고_폐기한_개수를_반환한다() {
        // given
        String sameLoginSessionId = randomUUID();
        String otherLoginSessionId = randomUUID();

        RefreshToken activeToken1 = saveToken("a".repeat(64), sameLoginSessionId);
        RefreshToken activeToken2 = saveToken("b".repeat(64), sameLoginSessionId);
        RefreshToken revokedToken = saveToken("c".repeat(64), sameLoginSessionId);
        refreshTokenRepository.revokeByTokenHash("c".repeat(64), FIRST_REVOKED_AT);

        RefreshToken otherSessionToken = saveToken("d".repeat(64), otherLoginSessionId); // 다른 로그인세션 토큰 1개

        // when
        int revokedTokenCount = refreshTokenRepository.revokeAllByLoginSessionId(sameLoginSessionId, SECOND_REVOKED_AT);

        // then
        assertThat(revokedTokenCount).isEqualTo(2);
        assertThat(findRevokedAt(activeToken1)).isEqualTo(SECOND_REVOKED_AT);
        assertThat(findRevokedAt(activeToken2)).isEqualTo(SECOND_REVOKED_AT);
        assertThat(findRevokedAt(revokedToken)).isEqualTo(FIRST_REVOKED_AT);
        assertThat(findRevokedAt(otherSessionToken)).isNull();
    }

    private LocalDateTime findRevokedAt(RefreshToken refreshToken) {
        entityManager.clear();
        RefreshToken foundToken = entityManager.find(RefreshToken.class, refreshToken.getId());
        assertThat(foundToken).as("id=%d인 Refresh Token이 DB에 없다", refreshToken.getId()).isNotNull();

        return foundToken.getRevokedAt();
    }

    private RefreshToken saveToken(String tokenHash, String loginSessionId) {
        RefreshToken rt = RefreshToken.issue(memberId, tokenHash, loginSessionId, EXPIRES_AT);
        refreshTokenRepository.save(rt);
        entityManager.flush();
        return rt;
    }

    private String randomUUID() {
        return UUID.randomUUID().toString();
    }
}
