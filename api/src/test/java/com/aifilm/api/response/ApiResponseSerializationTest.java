package com.aifilm.api.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ApiResponseTestController.class)
@AutoConfigureMockMvc(addFilters = false)
class ApiResponseSerializationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 성공_응답은_status_code_message_data_순으로_직렬화된다() throws Exception {
        String body = mockMvc.perform(get("/test/api-response/success"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).isEqualTo("""
                {"status":200,"code":"SUCCESS","message":"요청에 성공했습니다.","data":"aifilm"}""");
    }

    @Test
    void 실패_응답도_같은_필드_순서로_직렬화하고_data는_null로_errors는_생략한다() throws Exception {
        String body = mockMvc.perform(get("/test/api-response/fail"))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).isEqualTo("""
                {"status":404,"code":"TEST_404_1","message":"테스트 리소스를 찾을 수 없습니다.","data":null}""");
    }

    @Test
    void 입력값_검증_실패_응답은_data_다음에_errors를_직렬화한다() throws Exception {
        String body = mockMvc.perform(get("/test/api-response/fail-with-errors"))
                .andExpect(status().isBadRequest())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).isEqualTo("""
                {"status":400,"code":"TEST_400_1","message":"테스트 입력값이 올바르지 않습니다.","data":null,"errors":[{"field":"name","reason":"필수 값입니다."}]}""");
    }

}
