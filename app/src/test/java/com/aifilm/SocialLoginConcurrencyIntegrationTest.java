package com.aifilm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.aifilm.domain.auth.SocialIdTokenVerifier;
import com.aifilm.domain.auth.SocialUser;
import com.aifilm.domain.member.AuthProvider;
import com.aifilm.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// 같은 소셜계정의 첫 로그인이 동시에 여러번 와도 실제 MySQL에서 회원이 한 명만 생기는지 확인한다.
// 요청을 동시에 출발시켜도 UNIQUE 충돌이 매번 난다는 보장은 없다. 충돌 여부와 상관없이 지켜야 할 결과(회원 1명만 생성/isNewMember가 true인 응답 1번)를 확인한다.
@IntegrationTest
@AutoConfigureMockMvc
class SocialLoginConcurrencyIntegrationTest {
    private static final String SOCIAL_LOGIN_PATH = "/api/v1/auth/oauth/{provider}";
    private static final String ID_TOKEN = "eyJraWQiOiJrYWthby1rZXkifQ.login-it-id-token.signature";
    private static final String PROVIDER_USER_ID = "login-it-4012345678";
    private static final int REQUEST_COUNT = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    // 카카오 공개키를 실제로 받아오지 않도록 검증기만 가짜로 바꾼다. 회원 찾기/가입/토큰발급은 실제 빈과 DB로 실행된다.
    @MockitoBean
    private SocialIdTokenVerifier socialIdTokenVerifier;

    // 테스트 전의 가장 큰 회원 ID. 이 값보다 큰 ID가 이 테스트가 만든 회원이라, then 절에서 세고 @AfterEach에서 지울 때 기준으로 쓴다.
    private long lastMemberIdBeforeTest;

    @BeforeEach
    void rememberLastMemberId() throws SQLException {
        lastMemberIdBeforeTest = selectLong("SELECT COALESCE(MAX(id), 0) FROM member_account");
    }

    @AfterEach
    void deleteTestData() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            // FK가 있으므로 회원을 참조하는 테이블부터 지운다.
            for (String sql : List.of(
                    "DELETE FROM refresh_token WHERE member_id > ?",
                    "DELETE FROM member_auth WHERE member_id > ?",
                    "DELETE FROM member_account WHERE id > ?"
            )) {
                try (PreparedStatement delete = connection.prepareStatement(sql)) {
                    delete.setLong(1, lastMemberIdBeforeTest);
                    delete.executeUpdate();
                }
            }
        }
    }

    @Test
    void 같은_소셜계정으로_동시에_로그인해도_회원은_한명만_생긴다() throws Exception {
        // given
        given(socialIdTokenVerifier.verify(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(new SocialUser(PROVIDER_USER_ID, null, null));

        // when
        List<LoginResult> results = loginAtTheSameTime(REQUEST_COUNT);

        // then
        assertThat(results).extracting(LoginResult::status).containsOnly(200);
        assertThat(results).filteredOn(LoginResult::isNewMember).hasSize(1);
        assertThat(selectLong("SELECT COUNT(*) FROM member_account WHERE id > ?", lastMemberIdBeforeTest))
                .isEqualTo(1);
        assertThat(selectLong("SELECT COUNT(*) FROM member_auth WHERE provider = 'KAKAO' AND provider_user_id = ?",
                PROVIDER_USER_ID))
                .isEqualTo(1);
    }

    private long selectLong(String sql, Object... params) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                statement.setObject(i + 1, params[i]);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    // 로그인 요청을 보내는 모든 스레드를 BLOCK시켰다가, 준비가 되면 한번에 풀어서 동시에 요청을 보내도록 한다.
    private List<LoginResult> loginAtTheSameTime(int requestCount) throws Exception {
        CountDownLatch readyLatch = new CountDownLatch(requestCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<LoginResult>> futures = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(requestCount)) {
            for (int i = 0; i < requestCount; i++) {
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await();
                    return requestSocialLogin();
                }));
            }
            readyLatch.await();
            // 모든 로그인 요청 스레드를 동시에 실행시킨다.
            startLatch.countDown();

            List<LoginResult> results = new ArrayList<>();
            for (Future<LoginResult> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private LoginResult requestSocialLogin() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post(SOCIAL_LOGIN_PATH, "kakao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken": "%s"}""".formatted(ID_TOKEN)))
                .andReturn()
                .getResponse();

        return new LoginResult(response.getStatus(), response.getContentAsString());
    }

    private record LoginResult(int status, String body) {
        boolean isNewMember() {
            return JsonPath.read(body, "$.data.isNewMember");
        }
    }
}
