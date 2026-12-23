package com.aifilm.api.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

// 핸들러를 따로 @Import하지 않는다. @WebMvcTest가 @RestControllerAdvice를 슬라이스에 포함하는지도 함께 검증된다.
@WebMvcTest(ExceptionTestController.class)
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void BusinessException_발생_시_ErrorReason의_상태_코드_메시지를_응답한다() throws Exception {
        mockMvc.perform(get("/test/exceptions/business"))
                .andExpectAll(failResponse(409, "TEST_409_1"))
                .andExpect(jsonPath("$.message").value("테스트 리소스가 이미 존재합니다."));
    }

    @Test
    void 예상하지_못한_예외_발생_시_내부_정보를_숨기고_500_INTERNAL_SERVER_ERROR를_응답한다() throws Exception {
        String body = mockMvc.perform(get("/test/exceptions/unexpected"))
                .andExpectAll(failResponse(500, "COMMON_500_1"))
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).doesNotContain("내부 구현 정보");
    }

    @Test
    void 존재하지_않는_경로_요청_시_404_NOT_FOUND를_응답한다() throws Exception {
        mockMvc.perform(get("/test/exceptions/none"))
                .andExpectAll(failResponse(404, "COMMON_404_1"));
    }

    @Test
    void 지원하지_않는_HTTP_메서드로_요청_시_405_METHOD_NOT_ALLOWED와_Allow_헤더를_응답한다() throws Exception {
        mockMvc.perform(post("/test/exceptions/business"))
                .andExpectAll(failResponse(405, "COMMON_405_1"))
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")));
    }

    @Test
    void 지원하지_않는_Content_Type으로_요청_시_415_UNSUPPORTED_MEDIA_TYPE을_응답한다() throws Exception {
        mockMvc.perform(post("/test/exceptions/json")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("aifilm"))
                .andExpectAll(failResponse(415, "COMMON_415_1"));
    }

    @Test
    void 요청_본문_검증_실패_시_400_BAD_REQUEST와_필드별_오류를_응답한다() throws Exception {
        mockMvc.perform(post("/test/exceptions/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpectAll(validationFailResponse("COMMON_400_1"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].reason").isNotEmpty());
    }

    @Test
    void 경로_변수_검증_실패_시_400_BAD_REQUEST와_해당_변수의_오류를_응답한다() throws Exception {
        mockMvc.perform(get("/test/exceptions/path/{id}", 0))
                .andExpectAll(validationFailResponse("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(jsonPath("$.errors[0].reason").isNotEmpty());
    }

    @Test
    void 반환값_검증_실패_시_필드_오류_없이_500_INTERNAL_SERVER_ERROR를_응답한다() throws Exception {
        mockMvc.perform(get("/test/exceptions/return-value"))
                .andExpectAll(failResponse(500, "COMMON_500_1"));
    }

    @Test
    void 필수_파라미터_누락_시_400_BAD_REQUEST와_누락된_파라미터명을_응답한다() throws Exception {
        mockMvc.perform(get("/test/exceptions/param"))
                .andExpectAll(validationFailResponse("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("count"))
                .andExpect(jsonPath("$.errors[0].reason").value("필수 값입니다."));
    }

    @Test
    void 파라미터_타입_불일치_시_입력값을_숨기고_400_BAD_REQUEST를_응답한다() throws Exception {
        String body = mockMvc.perform(get("/test/exceptions/param").param("count", "aifilm-value"))
                .andExpectAll(validationFailResponse("COMMON_400_1"))
                .andExpect(jsonPath("$.errors[0].field").value("count"))
                .andExpect(jsonPath("$.errors[0].reason").value("형식이 올바르지 않습니다."))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).doesNotContain("aifilm-value");
    }

    @Test
    void JSON_파싱_실패_시_400_BAD_REQUEST와_COMMON_400_2를_응답한다() throws Exception {
        mockMvc.perform(post("/test/exceptions/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":"))
                .andExpectAll(failResponse(400, "COMMON_400_2"));
    }

    // 검증 실패 응답 공통 형태: 400이고 data는 null로 포함되며, errors에 필드별 오류가 담긴다.
    private static ResultMatcher[] validationFailResponse(String code) {
        return new ResultMatcher[]{
                status().isBadRequest(),
                jsonPath("$.status").value(400),
                jsonPath("$.code").value(code),
                jsonPath("$.data").value(nullValue()),
                jsonPath("$.errors").isArray()
        };
    }

    // 실패 응답 공통 형태: 본문 status와 HTTP 상태가 같고, data는 null로 포함되며, errors는 없다.
    private static ResultMatcher[] failResponse(int httpStatus, String code) {
        return new ResultMatcher[]{
                status().is(httpStatus),
                jsonPath("$.status").value(httpStatus),
                jsonPath("$.code").value(code),
                jsonPath("$.data").value(nullValue()),
                jsonPath("$.errors").doesNotExist()
        };
    }

}
