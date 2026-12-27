package com.aifilm;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.domain.member.MemberRole;
import com.aifilm.support.IntegrationTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

// Actuator 엔드포인트 중 health만 HTTP로 노출하고, 토큰 없이 호출 가능하다.
// 실행모드와 상관없이 health 체크가 동작하는지 확인한다.
@IntegrationTest
@AutoConfigureMockMvc
class ActuatorEndpointTest {

    private static final String BEARER_PREFIX = "Bearer ";

    // api 모듈의 SecurityConfig가 적용된다
    @Nested
    class API와_Worker를_모두_켰을_때 {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private AccessTokenIssuer accessTokenIssuer;

        @Test
        void 토큰이_없어도_health로_UP_상태만_확인할_수_있다() throws Exception {
            // when & then
            mockMvc.perform(get("/actuator/health"))
                    .andExpectAll(
                            status().isOk(),
                            jsonPath("$.status").value("UP"),
                            jsonPath("$.components").doesNotExist()
                    );
        }

        // 두 경로는 허용목록(permitAll)에 없어서 Security가 먼저 401을 반환한다.
        @ParameterizedTest
        @ValueSource(strings = {"/actuator/env", "/actuator/beans"})
        void health_외의_엔드포인트는_토큰_없이_호출하면_401로_실패한다(String path) throws Exception {
            // when & then
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized());

        }

        // 로그인을 해야 Security를 지나서, 엔드포인트가 노출되어 있는지 확인할 수 있다.
        @ParameterizedTest
        @ValueSource(strings = {"/actuator/env", "/actuator/beans"})
        void health_외의_엔드포인트는_로그인해도_HTTP로_노출되지_않는다(String path) throws Exception {
            // given
            String validAccessToken = accessTokenIssuer.issue(1L, MemberRole.MEMBER);

            // when & then
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + validAccessToken))
                    .andExpect(status().isNotFound());
        }
    }

    // api 모듈이 꺼져 SecurityConfig가 없으므로 Spring Boot 기본 Security가 적용된다.
    @Nested
    @TestPropertySource(properties = {
            "aifilm.api.enabled=false",
            "aifilm.worker.enabled=true"
    })
    class Worker만_켰을_때 {

        @Autowired
        private MockMvc mockMvc;

        @Test
        void API_모듈_없이도_토큰_없이_health로_UP_상태를_확인할_수_있다() throws Exception {
            // when & then
            mockMvc.perform(get("/actuator/health"))
                    .andExpectAll(
                            status().isOk(),
                            jsonPath("$.status").value("UP")
                    );
        }
    }
}
