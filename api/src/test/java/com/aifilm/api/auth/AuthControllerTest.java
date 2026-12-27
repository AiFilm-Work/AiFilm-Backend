package com.aifilm.api.auth;

import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aifilm.api.auth.dto.LoginResponse;
import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.api.support.ControllerTest;
import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import com.aifilm.domain.member.AuthProvider;
import com.epages.restdocs.apispec.ResourceSnippetParameters;
import com.epages.restdocs.apispec.ResourceSnippetParametersBuilder;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@ControllerTest(controllers = AuthController.class)
class AuthControllerTest {

    private static final String SOCIAL_LOGIN_PATH = "/api/v1/auth/oauth/{provider}";
    private static final String LOGOUT_PATH = "/api/v1/auth/logout";
    private static final String TOKEN_REFRESH_PATH = "/api/v1/auth/refresh";

    private static final String ID_TOKEN = "eyJraWQiOiJrYWthby1rZXkifQ.kakao-id-token.signature";
    private static final String ACCESS_TOKEN = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.access-token-signature";
    private static final String REFRESH_TOKEN = "kq3V0b2xf8mZcJ1pQx7RtYw2nL5aB9cD";
    private static final String NEW_ACCESS_TOKEN = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.new-access-token-signature";
    private static final String NEW_REFRESH_TOKEN = "sadgrewgergsdfsdsthhfhgseherherg";

    private static final String LOGIN_REQUEST_BODY = """
            {"idToken": "%s"}""".formatted(ID_TOKEN);
    private static final String LOGOUT_REQUEST_BODY = """
            {"refreshToken": "%s"}""".formatted(REFRESH_TOKEN);
    private static final String TOKEN_REFRESH_REQUEST_BODY = """
            {"refreshToken": "%s"}""".formatted(REFRESH_TOKEN);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private LogoutService logoutService;

    @MockitoBean
    private TokenRefreshService tokenRefreshService;

    @Test
    void 소셜_로그인_성공_시_200_OK와_토큰을_응답한다() throws Exception {
        // given
        given(authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(new LoginResponse(ACCESS_TOKEN, 1_800L, REFRESH_TOKEN, 2_592_000L, true));

        // when & then
        requestSocialLogin("kakao", LOGIN_REQUEST_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value(ACCESS_TOKEN))
                .andExpect(jsonPath("$.data.refreshToken").value(REFRESH_TOKEN))
                .andExpect(jsonPath("$.data.isNewMember").value(true))
                .andDo(document("auth-social-login", resource(socialLoginDocs()
                        .responseFields(
                                fieldWithPath("status").type(JsonFieldType.NUMBER).description("HTTP 상태 코드"),
                                fieldWithPath("code").type(JsonFieldType.STRING).description("응답 코드"),
                                fieldWithPath("message").type(JsonFieldType.STRING).description("응답 메시지"),
                                fieldWithPath("data.accessToken").type(JsonFieldType.STRING)
                                        .description("API 호출에 쓰는 Access Token (JWT)"),
                                fieldWithPath("data.accessTokenExpiresIn").type(JsonFieldType.NUMBER)
                                        .description("Access Token 유효 시간(초). 1800 = 30분"),
                                fieldWithPath("data.refreshToken").type(JsonFieldType.STRING)
                                        .description("Access Token 재발급에 쓰는 Refresh Token"),
                                fieldWithPath("data.refreshTokenExpiresIn").type(JsonFieldType.NUMBER)
                                        .description("Refresh Token 유효 시간(초). 2592000 = 30일"),
                                fieldWithPath("data.isNewMember").type(JsonFieldType.BOOLEAN)
                                        .description("이번 로그인으로 새로 가입했으면 true"))
                        .build())));
    }

    @Test
    void 토큰_재발급_성공_시_200_OK와_새_토큰들을_유효시간과_함께_응답한다() throws Exception {
        // given
        given(tokenRefreshService.refreshTokens(REFRESH_TOKEN))
                .willReturn(new TokenRefreshResponse(NEW_ACCESS_TOKEN, 1_800L, NEW_REFRESH_TOKEN, 2_592_000L));

        // when & then
        requestTokenRefresh(TOKEN_REFRESH_REQUEST_BODY)
                .andExpectAll(
                        status().isOk(),
                        jsonPath("$.code").value("SUCCESS"),
                        jsonPath("$.data.accessToken").value(NEW_ACCESS_TOKEN),
                        jsonPath("$.data.accessTokenExpiresIn").value(1_800L),
                        jsonPath("$.data.refreshToken").value(NEW_REFRESH_TOKEN),
                        jsonPath("$.data.refreshTokenExpiresIn").value(2_592_000L)
                ).andDo(document("auth-refresh", resource(tokenRefreshDocs()
                        .responseFields(
                                fieldWithPath("status").type(JsonFieldType.NUMBER).description("HTTP 상태 코드"),
                                fieldWithPath("code").type(JsonFieldType.STRING).description("응답 코드"),
                                fieldWithPath("message").type(JsonFieldType.STRING).description("응답 메시지"),
                                fieldWithPath("data.accessToken").type(JsonFieldType.STRING)
                                        .description("API 호출에 쓰는 Access Token (JWT)"),
                                fieldWithPath("data.accessTokenExpiresIn").type(JsonFieldType.NUMBER)
                                        .description("Access Token 유효 시간(초). 1800 = 30분"),
                                fieldWithPath("data.refreshToken").type(JsonFieldType.STRING)
                                        .description("다음 재발급에 쓰는 새 Refresh Token. 요청에 쓴 Refresh Token은 더 쓸 수 없다"),
                                fieldWithPath("data.refreshTokenExpiresIn").type(JsonFieldType.NUMBER)
                                        .description("Refresh Token 유효 시간(초). 2592000 = 30일")
                        ).build())));
    }

    @Test
    void 로그아웃_성공_시_200_OK와_null_data를_응답한다() throws Exception {
        // when & then
        requestLogout(LOGOUT_REQUEST_BODY)
                .andExpectAll(
                        status().isOk(),
                        jsonPath("$.code").value("SUCCESS"),
                        jsonPath("$.data").value(nullValue())
                )
                .andDo(document("auth-logout", resource(logoutDocs()
                        .responseFields(
                                fieldWithPath("status").type(JsonFieldType.NUMBER).description("HTTP 상태 코드"),
                                fieldWithPath("code").type(JsonFieldType.STRING).description("응답 코드"),
                                fieldWithPath("message").type(JsonFieldType.STRING).description("응답 메시지"),
                                fieldWithPath("data").type(JsonFieldType.NULL).description("돌려줄 값이 없어 항상 null")
                        ).build()))
                );

        then(logoutService).should().logout(REFRESH_TOKEN);
    }

    @Test
    void 지원하지_않는_소셜_로그인_방식_요청_시_400_BAD_REQUEST를_응답한다() throws Exception {
        // when & then
        requestSocialLogin("naver", LOGIN_REQUEST_BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("provider"))
                .andDo(document("auth-social-login-invalid-provider", resource(socialLoginDocs()
                        .responseFields(failureResponseFieldsWithErrors())
                        .build())));

        then(authService).shouldHaveNoInteractions();
    }

    @Test
    void 공백인_ID_토큰으로_로그인_요청_시_400_BAD_REQUEST를_응답한다() throws Exception {
        // given
        String blankIdTokenBody = """
                {"idToken": " "}""";

        // when & then
        requestSocialLogin("kakao", blankIdTokenBody)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("idToken"))
                .andDo(document("auth-social-login-blank-id-token", resource(socialLoginDocs()
                        .responseFields(failureResponseFieldsWithErrors())
                        .build())));

        then(authService).shouldHaveNoInteractions();
    }

    @Test
    void ID_토큰_검증_실패_시_401_UNAUTHORIZED를_응답한다() throws Exception {
        // given
        given(authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .willThrow(new BusinessException(AuthErrorCode.INVALID_SOCIAL_ID_TOKEN));

        // when & then
        requestSocialLogin("kakao", LOGIN_REQUEST_BODY)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_1"))
                .andDo(document("auth-social-login-invalid-token", resource(socialLoginDocs()
                        .responseFields(failureResponseFields())
                        .build())));
    }

    @Test
    void 소셜_인증_제공자의_공개키_조회_실패_시_503_SERVICE_UNAVAILABLE을_응답한다() throws Exception {
        // given
        given(authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .willThrow(new BusinessException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE));

        // when & then
        requestSocialLogin("kakao", LOGIN_REQUEST_BODY)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AUTH_503_1"))
                .andDo(document("auth-social-login-provider-unavailable", resource(socialLoginDocs()
                        .responseFields(failureResponseFields())
                        .build())));
    }

    @Test
    void 공백인_Refresh_Token으로_재발급_요청_시_400_BAD_REQUEST를_응답한다() throws Exception {
        // given
        String blankRefreshTokenBody = """
                {"refreshToken": " "}""";

        // when & then
        requestTokenRefresh(blankRefreshTokenBody)
                .andExpectAll(
                        status().isBadRequest(),
                        jsonPath("$.code").value("COMMON_400_1"),
                        jsonPath("$.errors[0].field").value("refreshToken")
                ).andDo(document("auth-refresh-blank-refresh-token", resource(tokenRefreshDocs()
                        .responseFields(failureResponseFieldsWithErrors())
                        .build()))
                );

        then(tokenRefreshService).shouldHaveNoInteractions();
    }

    @Test
    void 쓸_수_없는_Refresh_Token으로_재발급_요청_시_401_UNAUTHORIZED를_응답한다() throws Exception {
        // given
        given(tokenRefreshService.refreshTokens(REFRESH_TOKEN))
                .willThrow(new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        // when & then
        requestTokenRefresh(TOKEN_REFRESH_REQUEST_BODY)
                .andExpectAll(
                        status().isUnauthorized(),
                        jsonPath("$.code").value("AUTH_401_3"),
                        jsonPath("$.data").value(nullValue())
                ).andDo(document("auth-refresh-invalid-refresh-token", resource(tokenRefreshDocs()
                        .responseFields(failureResponseFields())
                        .build()))
                );
    }

    @Test
    void 공백인_Refresh_Token으로_로그아웃_요청_시_400_BAD_REQUEST를_응답한다() throws Exception {
        // given
        String blankRefreshTokenBody = """
                {"refreshToken": " "}""";

        // when & then
        requestLogout(blankRefreshTokenBody)
                .andExpectAll(
                        status().isBadRequest(),
                        jsonPath("$.code").value("COMMON_400_1"),
                        jsonPath("$.errors[0].field").value("refreshToken")
                ).andDo(document("auth-logout-blank-refresh-token", resource(logoutDocs()
                        .responseFields(failureResponseFieldsWithErrors())
                        .build()))
                );

        then(logoutService).shouldHaveNoInteractions();
    }

    private ResultActions requestLogout(String body) throws Exception {
        return mockMvc.perform(post(LOGOUT_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions requestTokenRefresh(String body) throws Exception {
        return mockMvc.perform(post(TOKEN_REFRESH_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions requestSocialLogin(String provider, String body) throws Exception {
        return mockMvc.perform(post(SOCIAL_LOGIN_PATH, provider)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // 성공, 실패 문서가 Swagger에서 하나의 API로 합쳐지도록 태그, 요약, 설명을 함께 쓴다
    private static ResourceSnippetParametersBuilder socialLoginDocs() {
        return ResourceSnippetParameters.builder()
                .tag("인증")
                .summary("소셜 로그인")
                .description("""
                        카카오 또는 구글에서 발급받은 ID 토큰으로 로그인합니다.
                        경로 변수 `provider`에는 `kakao` 또는 `google`을 지정합니다.

                        로그인에 성공하면 AI FILM의 Access Token과 Refresh Token을 반환합니다.
                        유효 시간은 남은 초입니다. 이번 로그인에서 새로 가입한 회원은 `isNewMember`가 `true`입니다.

                        - 지원하지 않는 로그인 방식, 빈 ID 토큰: `COMMON_400_1`
                        - ID 토큰 검증 실패: `AUTH_401_1`
                        - 카카오, 구글의 공개 키를 가져오지 못함: `AUTH_503_1`
                        """)
                .pathParameters(parameterWithName("provider").description("로그인 방식. kakao 또는 google"))
                .requestFields(fieldWithPath("idToken").type(JsonFieldType.STRING)
                        .description("카카오, 구글 SDK에서 받은 ID 토큰"));
    }

    private static ResourceSnippetParametersBuilder tokenRefreshDocs() {
        return ResourceSnippetParameters.builder()
                .tag("인증")
                .summary("토큰 재발급")
                .description("""
                        만료되지 않고, 폐기된 적 없는 Refresh Token으로 재발급을 요청하면,
                        새로운 Access Token과 Refresh Token을 각 토큰의 새 유효시간과 함께 반환합니다.
                        유효 시간은 남은 초입니다.

                        Refresh Token은 한번만 쓸 수 있으므로, 응답으로 받은 새 Refresh Token으로 바로 바꿔 저장해야 합니다.
                        이미 쓴 Refresh Token으로 다시 요청하면 탈취로 보고, 그 로그인 세션에서 발급한 Refresh Token을 모두 폐기합니다.
                        같은 Refresh Token으로 재발급을 동시에 여러번 보내지 말고, 한번에 하나만 보내주세요.

                        - 빈 Refresh Token(요청 본문의 refreshToken 값이 비어 있는 경우): `COMMON_400_1`
                        - DB에 없는 Refresh Token: `AUTH_401_3`
                        - 만료시각이 지나 이미 만료된 토큰: `AUTH_401_3`
                        - 이미 써서 폐기된 토큰: `AUTH_401_3`
                        - 이미 만료되고, 폐기도 된 토큰: `AUTH_401_3`
                        """)
                .requestFields(fieldWithPath("refreshToken").type(JsonFieldType.STRING)
                        .description("로그인 또는 재발급 때 받은 Refresh Token"));
    }

    private static ResourceSnippetParametersBuilder logoutDocs() {
        return ResourceSnippetParameters.builder()
                .tag("인증")
                .summary("로그아웃")
                .description("""
                        로그인 또는 재발급 때 받은 Refresh Token을 폐기합니다. Access Token 없이 호출합니다.
                        이미 폐기됐거나 없는 토큰이어도 200으로 응답하므로, 같은 요청을 다시 보내도 결과가 같습니다.
                        Access Token은 서버에 저장하지 않아 만료될 때까지 유효하므로, 앱/웹 프론트에서 바로 지워야 합니다.

                        - 빈 Refresh Token: `COMMON_400_1`
                        """)
                .requestFields(fieldWithPath("refreshToken").type(JsonFieldType.STRING)
                        .description("로그인 또는 재발급 때 받은 Refresh Token"));
    }

    private static List<FieldDescriptor> failureResponseFields() {
        return List.of(
                fieldWithPath("status").type(JsonFieldType.NUMBER).description("HTTP 상태 코드"),
                fieldWithPath("code").type(JsonFieldType.STRING).description("에러 코드"),
                fieldWithPath("message").type(JsonFieldType.STRING).description("에러 메시지"),
                fieldWithPath("data").type(JsonFieldType.NULL).description("실패 응답은 항상 null"));
    }

    private static List<FieldDescriptor> failureResponseFieldsWithErrors() {
        List<FieldDescriptor> fields = new ArrayList<>(failureResponseFields());
        fields.add(fieldWithPath("errors[].field").type(JsonFieldType.STRING).description("잘못된 필드명"));
        fields.add(fieldWithPath("errors[].reason").type(JsonFieldType.STRING).description("잘못된 이유"));
        return fields;
    }
}
