package com.aifilm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.support.IntegrationTest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class RefreshTokenReuseIntegrationTest {

    private static final String REFRESH_PATH = "/api/v1/auth/refresh";

    private static final String REVOKED_RAW_REFRESH_TOKEN = "WpzQClX7u3ATwoYh86DM4rNC-fvZzAwJSGxuZmqzihY";
    private static final String REVOKED_TOKEN_HASH = RefreshTokenHasher.hash(REVOKED_RAW_REFRESH_TOKEN);

    private static final String ACTIVE_RAW_REFRESH_TOKEN_1 = "frDiyNy-NnefH1nmFaiOL4B507lgWSrMoGkeQuEvA5U";
    private static final String ACTIVE_TOKEN_1_HASH = RefreshTokenHasher.hash(ACTIVE_RAW_REFRESH_TOKEN_1);

    private static final String ACTIVE_RAW_REFRESH_TOKEN_2 = "v7-ECotaoHKcsXM37U7gjNSznlYgZvHoqQqynYrKiqM";
    private static final String ACTIVE_TOKEN_2_HASH = RefreshTokenHasher.hash(ACTIVE_RAW_REFRESH_TOKEN_2);

    private static final String LOGIN_SESSION_ID = "reuse-it-7c1e9a52-4b3d-4f8a-9e21-6d";

    // 통합 테스트는 앱의 실제 시계를 쓰므로, 만료 때문에 막히지 않게 먼 미래로 둔다
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2099, 12, 31, 0, 0);
    private static final LocalDateTime REVOKED_AT = LocalDateTime.of(2026, 12, 1, 10, 0);

    private static final String TOKEN_REFRESH_REQUEST_BODY = """
            {"refreshToken": "%s"}""".formatted(REVOKED_RAW_REFRESH_TOKEN);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DataSource dataSource;

    private long memberId;

    @BeforeEach
    void setUp() throws SQLException {
        memberId = insertMember();
        insertRefreshToken(REVOKED_TOKEN_HASH, REVOKED_AT);
        insertRefreshToken(ACTIVE_TOKEN_1_HASH, null);
        insertRefreshToken(ACTIVE_TOKEN_2_HASH, null);
    }

    @AfterEach
    void deleteTestData() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement deleteTokens = connection.prepareStatement(
                        "DELETE FROM refresh_token WHERE login_session_id = ?");
                PreparedStatement deleteMember = connection.prepareStatement(
                        "DELETE FROM member_account WHERE id = ?")) {
            // FK가 있으므로 회원을 참조하는 토큰부터 지운다
            deleteTokens.setString(1, LOGIN_SESSION_ID);
            deleteTokens.executeUpdate();
            deleteMember.setLong(1, memberId);
            deleteMember.executeUpdate();
        }
    }

    // 재사용을 감지하면 해당 로그인 세션 토큰들의 폐기(커밋)와, 401응답이 모두 실행되어야 한다.
    // 단위 테스트에서는 @Transactional이 동작하지 않으므로, 커밋여부는 이 통합 테스트로만 확인할 수 있다.
    @Test
    void 이미_폐기된_Refresh_Token으로_재발급_요청을_하면_401로_응답하고_같은_로그인세션의_토큰들을_모두_폐기한다() throws Exception {
        // when
        mockMvc.perform(post(REFRESH_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TOKEN_REFRESH_REQUEST_BODY))
                .andExpectAll(
                        status().isUnauthorized(),
                        jsonPath("$.code").value("AUTH_401_3"),
                        jsonPath("$.data").value(nullValue())
                );

        // then
        assertThat(findRevokedAt(REVOKED_TOKEN_HASH)).isEqualTo(REVOKED_AT);

        LocalDateTime activeToken1RevokedAt = findRevokedAt(ACTIVE_TOKEN_1_HASH);
        LocalDateTime activeToken2RevokedAt = findRevokedAt(ACTIVE_TOKEN_2_HASH);

        assertThat(activeToken1RevokedAt).isNotNull();
        assertThat(activeToken2RevokedAt).isNotNull();
        assertThat(activeToken1RevokedAt).isEqualTo(activeToken2RevokedAt);
    }

    private long insertMember() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO member_account () VALUES ()", Statement.RETURN_GENERATED_KEYS)) {
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private void insertRefreshToken(String tokenHash, LocalDateTime revokedAt) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO refresh_token (member_id, token_hash, login_session_id, expires_at, revoked_at)
                        VALUES (?, ?, ?, ?, ?)""")) {
            insert.setLong(1, memberId);
            insert.setString(2, tokenHash);
            insert.setString(3, LOGIN_SESSION_ID);
            insert.setObject(4, EXPIRES_AT);
            insert.setObject(5, revokedAt, Types.TIMESTAMP);
            insert.executeUpdate();
        }
    }

    private LocalDateTime findRevokedAt(String tokenHash) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT revoked_at FROM refresh_token WHERE token_hash = ?")) {
            select.setString(1, tokenHash);

            try (ResultSet resultSet = select.executeQuery()) {
                assertThat(resultSet.next()).as("token_hash=%s인 Refresh Token이 없다.", tokenHash).isTrue();
                return resultSet.getObject("revoked_at", LocalDateTime.class);
            }
        }
    }
}
