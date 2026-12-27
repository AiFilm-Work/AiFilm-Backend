package com.aifilm.api.security;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.api.auth.token.AuthTokenConfig;
import com.aifilm.domain.auth.AuthErrorCode;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

// @ControllerTest는 MockMvc가 요청을 보낼 때 Spring Security 포함 서블릿 필터를 모두 빼기 때문에 @WebMvcTest를 직접 쓴다.
@WebMvcTest(controllers = SecurityTestController.class, properties = {
        "aifilm.token.access-token-signing-key=" + SecurityConfigTest.SIGNING_KEY,
        "aifilm.token.access-token-ttl=30m",
        "aifilm.token.refresh-token-ttl=30d",
        "aifilm.cors.allowed-origins=" + SecurityConfigTest.ALLOWED_ORIGIN
})
@Import({SecurityConfig.class, AuthTokenConfig.class, SecurityErrorResponseHandler.class})
class SecurityConfigTest {

    static final String SIGNING_KEY = "security-test-access-token-signing-key-0123456789";
    static final String ALLOWED_ORIGIN = "https://aifilm.life";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String MEMBER_ROLE = "MEMBER";
    private static final String ADMIN_ROLE = "ADMIN";


    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder accessTokenEncoder;

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/home",
            "/api/v1/movies/1",
            "/swagger-ui.html"
    })
    void 토큰_없이도_공개_조회_API와_Swagger_UI를_호출할_수_있다(String path) throws Exception {
        // when & then
        mockMvc.perform(get(path))
                .andExpect(status().isOk());
    }

    @Test
    void 토큰_없이도_소셜로그인을_호출할_수_있다() throws Exception {
        // when & then
        mockMvc.perform(post("/api/v1/auth/oauth/kakao"))
                .andExpect(status().isOk());
    }

    @Test
    void 토큰_없이_로그인이_필요한_API를_호출하면_401로_실패한다() throws Exception {
        // when & then
        mockMvc.perform(get("/test/security/me"))
                .andExpectAll(
                        status().isUnauthorized(),
                        jsonPath("$.status").value(AuthErrorCode.UNAUTHENTICATED.getStatus()),
                        jsonPath("$.code").value(AuthErrorCode.UNAUTHENTICATED.getCode()),
                        jsonPath("$.message").value(AuthErrorCode.UNAUTHENTICATED.getMessage()),
                        jsonPath("$.data").value(nullValue())
                );
    }

    @Test
    void 유효한_Access_Token이면_회원ID와_권한으로_인증된다() throws Exception {
        // given
        String accessToken = generateAccessToken(Instant.now().plus(Duration.ofMinutes(30)), MEMBER_ROLE);

        // when & then
        mockMvc.perform(get("/test/security/me").header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken))
                .andExpectAll(
                        status().isOk(),
                        jsonPath("$.memberId").value("1"),
                        jsonPath("$.authorities", hasItem("ROLE_MEMBER"))
                );
    }

    @Test
    void 만료된_Access_Token이면_401로_실패한다() throws Exception {
        // given
        // 서버간 시계차이로 만료 후 60초까지 봐주므로 만료시각보다 충분히 지난 시각으로 만든다.
        String expiredAccessToken = generateAccessToken(Instant.now().minus(Duration.ofHours(1)), MEMBER_ROLE);

        // when & then
        mockMvc.perform(get("/test/security/me").header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + expiredAccessToken))
                .andExpectAll(
                        status().isUnauthorized(),
                        jsonPath("$.status").value(AuthErrorCode.UNAUTHENTICATED.getStatus()),
                        jsonPath("$.code").value(AuthErrorCode.UNAUTHENTICATED.getCode()),
                        jsonPath("$.message").value(AuthErrorCode.UNAUTHENTICATED.getMessage()),
                        jsonPath("$.data").value(nullValue())
                );
    }

    @Test
    void 허용한_출처에서_온_CORS_사전요청은_보호_API여도_토큰_없이_통과한다() throws Exception {
        // when & then
        mockMvc.perform(options("/test/security/me")
                        .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                )
                .andExpectAll(
                        status().isOk(),
                        header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN)
                );
    }

    @Test
    void 일반_회원이_관리자_API를_호출하면_403으로_실패한다() throws Exception {
        // given
        String memberAccessToken = generateAccessToken(Instant.now().plus(Duration.ofMinutes(30)), MEMBER_ROLE);

        // when & then
        mockMvc.perform(
                        get("/api/v1/admin/movies").header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + memberAccessToken)
                )
                .andExpectAll(
                        status().is(AuthErrorCode.ACCESS_DENIED.getStatus()),
                        jsonPath("$.status").value(AuthErrorCode.ACCESS_DENIED.getStatus()),
                        jsonPath("$.code").value(AuthErrorCode.ACCESS_DENIED.getCode()),
                        jsonPath("$.message").value(AuthErrorCode.ACCESS_DENIED.getMessage()),
                        jsonPath("$.data").value(nullValue())
                );
    }

    @Test
    void 관리자는_관리자_API를_호출할_수_있다() throws Exception {
        // given
        String adminAccessToken = generateAccessToken(Instant.now().plus(Duration.ofMinutes(30)), ADMIN_ROLE);

        // when & then
        mockMvc.perform(get("/api/v1/admin/movies").header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminAccessToken))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/auth/oauth/kakao",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout"
    })
    void 만료된_Access_Token이_붙어_있어도_로그인_재발급_로그아웃을_호출할_수_있다(String path) throws Exception {
        // given
        String expiredAccessToken = generateAccessToken(Instant.now().minus(Duration.ofHours(1)), MEMBER_ROLE);

        // when & then
        mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + expiredAccessToken))
                .andExpect(status().isOk());
    }

    private String generateAccessToken(Instant expiresAt, String role) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .claim(AccessTokenIssuer.ROLE_CLAIM, role)
                .issuedAt(expiresAt.minus(Duration.ofMinutes(30)))
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return accessTokenEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

}
