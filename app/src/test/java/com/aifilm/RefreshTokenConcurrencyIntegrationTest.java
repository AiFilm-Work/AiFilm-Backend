package com.aifilm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.aifilm.api.auth.token.RefreshTokenHasher;
import com.aifilm.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

// 앱이 같은 Refresh Token으로 재발급을 두 번 보내면(동시 요청, 응답 유실 후 재시도) 정상 사용자도 강제 로그아웃되는지 확인한다.
// 늦은 요청은 먼저 끝난 재발급이 폐기한 토큰을 보게 되어 재사용으로 판정되고, 세션 전체를 폐기한다.
// 두 요청이 겹치면 늦은 쪽의 조건부 UPDATE가 행 잠금을 기다렸다가 0행이 되므로, 타이밍과 상관없이 매번 같은 결과가 나온다.
@IntegrationTest
@AutoConfigureMockMvc
class RefreshTokenConcurrencyIntegrationTest {

    private static final int REQUEST_COUNT = 2;
    private static final String RAW_REFRESH_TOKEN = "Kq3vT8mZ-hRw1YxN5cJ0pLdF7sGuB2eAoW9iXyH4nE6";
    private static final String LOGIN_SESSION_ID = "concurrent-it-3f8b1d2e-9a4c-4e7b-b6";
    // 통합 테스트는 앱의 실제 시계를 쓰므로, 만료 때문에 막히지 않게 먼 미래로 둔다
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2099, 12, 31, 0, 0);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DataSource dataSource;

    private long memberId;

    @BeforeEach
    void setUp() throws SQLException {
        memberId = insertMember();
        insertRefreshToken(RefreshTokenHasher.hash(RAW_REFRESH_TOKEN));
    }

    @AfterEach
    void deleteTestData() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement deleteTokens = connection.prepareStatement(
                        "DELETE FROM refresh_token WHERE login_session_id = ?");
                PreparedStatement deleteMember = connection.prepareStatement(
                        "DELETE FROM member_account WHERE id = ?")) {
            // 재발급으로 새로 저장된 토큰도 같은 로그인 세션이라 함께 지워진다. FK가 있으므로 토큰부터 지운다
            deleteTokens.setString(1, LOGIN_SESSION_ID);
            deleteTokens.executeUpdate();
            deleteMember.setLong(1, memberId);
            deleteMember.executeUpdate();
        }
    }

    @Test
    void 같은_Refresh_Token으로_동시에_재발급하면_성공한_쪽이_받은_새_토큰도_쓸_수_없게된다() throws Exception {
        // when
        List<RefreshResult> refreshResults = refreshAtTheSameTime(RAW_REFRESH_TOKEN);

        // then
        assertThat(refreshResults).extracting(RefreshResult::status).containsExactlyInAnyOrder(200, 401);

        String newRefreshToken = refreshResults.stream()
                .filter(refreshResult -> refreshResult.status() == 200)
                .findFirst()
                .orElseThrow()
                .refreshToken();

        assertThat(requestRefresh(newRefreshToken).status()).isEqualTo(401);
        assertThat(countActiveTokens()).isZero();
    }

    private List<RefreshResult> refreshAtTheSameTime(String rawRefreshToken) throws Exception {
        CountDownLatch readyLatch = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<RefreshResult>> futures = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT)) {
            for (int i = 0; i < REQUEST_COUNT; i++) {
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await();
                    return requestRefresh(rawRefreshToken);
                }));
            }
            readyLatch.await();
            startLatch.countDown();

            List<RefreshResult> results = new ArrayList<>();
            for (Future<RefreshResult> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private RefreshResult requestRefresh(String rawRefreshToken) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}""".formatted(rawRefreshToken)))
                .andReturn()
                .getResponse();

        return new RefreshResult(response.getStatus(), response.getContentAsString());
    }

    private long countActiveTokens() throws SQLException {
        String sql = "SELECT COUNT(*) FROM refresh_token WHERE login_session_id = ? AND revoked_at IS NULL";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(sql)) {

            select.setString(1, LOGIN_SESSION_ID);
            try (ResultSet resultSet = select.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private void insertRefreshToken(String tokenHash) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO refresh_token (member_id, token_hash, login_session_id, expires_at)
                        VALUES (?, ?, ?, ?)""")) {
            insert.setLong(1, memberId);
            insert.setString(2, tokenHash);
            insert.setString(3, LOGIN_SESSION_ID);
            insert.setObject(4, EXPIRES_AT);
            insert.executeUpdate();
        }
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

    private record RefreshResult(int status, String body) {
        String refreshToken() {
            return JsonPath.read(body, "$.data.refreshToken");
        }
    }

}
