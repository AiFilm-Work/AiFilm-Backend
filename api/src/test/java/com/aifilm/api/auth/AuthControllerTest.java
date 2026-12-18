package com.aifilm.api.auth;

import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aifilm.api.auth.dto.LoginResponse;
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
    private static final String ID_TOKEN = "eyJraWQiOiJrYWthby1rZXkifQ.kakao-id-token.signature";
    private static final String ACCESS_TOKEN = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.access-token-signature";
    private static final String REFRESH_TOKEN = "kq3V0b2xf8mZcJ1pQx7RtYw2nL5aB9cD";
    private static final String REQUEST_BODY = """
            {"idToken": "%s"}""".formatted(ID_TOKEN);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void 소셜_로그인을_하면_토큰들과_새_회원인지_여부를_응답한다() throws Exception {
        // given
        given(authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .willReturn(new LoginResponse(ACCESS_TOKEN, 1_800, REFRESH_TOKEN, 2_592_000, true));

        // when & then
        requestSocialLogin("kakao", REQUEST_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value(ACCESS_TOKEN))
                .andExpect(jsonPath("$.data.refreshToken").value(REFRESH_TOKEN))
                .andExpect(jsonPath("$.data.isNewMember").value(true))
                .andDo(document("auth-social-login", resource(socialLoginParameters()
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
    void 지원하지_않는_로그인_방식이면_400을_응답하고_로그인하지_않는다() throws Exception {
        // when & then
        requestSocialLogin("naver", REQUEST_BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("provider"))
                .andDo(document("auth-social-login-invalid-provider", resource(socialLoginParameters()
                        .responseFields(failureFieldsWithErrors())
                        .build())));

        then(authService).shouldHaveNoInteractions();
    }

    @Test
    void ID_토큰이_비어_있으면_400을_응답하고_로그인하지_않는다() throws Exception {
        // given
        String blankIdTokenBody = """
                {"idToken": " "}""";

        // when & then
        requestSocialLogin("kakao", blankIdTokenBody)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("idToken"))
                .andDo(document("auth-social-login-blank-id-token", resource(socialLoginParameters()
                        .responseFields(failureFieldsWithErrors())
                        .build())));

        then(authService).shouldHaveNoInteractions();
    }

    @Test
    void ID_토큰_검증에_실패하면_401을_응답한다() throws Exception {
        // given
        given(authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .willThrow(new BusinessException(AuthErrorCode.INVALID_SOCIAL_ID_TOKEN));

        // when & then
        requestSocialLogin("kakao", REQUEST_BODY)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_1"))
                .andDo(document("auth-social-login-invalid-token", resource(socialLoginParameters()
                        .responseFields(failureFields())
                        .build())));
    }

    @Test
    void 소셜_인증_제공자의_공개_키를_가져오지_못하면_503을_응답한다() throws Exception {
        // given
        given(authService.login(AuthProvider.KAKAO, ID_TOKEN))
                .willThrow(new BusinessException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE));

        // when & then
        requestSocialLogin("kakao", REQUEST_BODY)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AUTH_503_1"))
                .andDo(document("auth-social-login-provider-unavailable", resource(socialLoginParameters()
                        .responseFields(failureFields())
                        .build())));
    }

    private ResultActions requestSocialLogin(String provider, String body) throws Exception {
        return mockMvc.perform(post(SOCIAL_LOGIN_PATH, provider)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // 성공, 실패 문서가 Swagger에서 하나의 API로 합쳐지도록 태그, 요약, 설명을 함께 쓴다
    private static ResourceSnippetParametersBuilder socialLoginParameters() {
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

    private static List<FieldDescriptor> failureFields() {
        return List.of(
                fieldWithPath("status").type(JsonFieldType.NUMBER).description("HTTP 상태 코드"),
                fieldWithPath("code").type(JsonFieldType.STRING).description("에러 코드"),
                fieldWithPath("message").type(JsonFieldType.STRING).description("에러 메시지"),
                fieldWithPath("data").type(JsonFieldType.NULL).description("실패 응답은 항상 null"));
    }

    private static List<FieldDescriptor> failureFieldsWithErrors() {
        List<FieldDescriptor> fields = new ArrayList<>(failureFields());
        fields.add(fieldWithPath("errors[].field").type(JsonFieldType.STRING).description("잘못된 입력 이름"));
        fields.add(fieldWithPath("errors[].reason").type(JsonFieldType.STRING).description("잘못된 이유"));
        return fields;
    }
}
