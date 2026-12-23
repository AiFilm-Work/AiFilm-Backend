package com.aifilm.api.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

// CORS 확인용 테스트 컨트롤러만 올린다. 지정하지 않으면 모든 컨트롤러가 올라와 서비스가 필요한 컨트롤러 때문에 뜨지 않는다.
@WebMvcTest(controllers = CorsTestController.class,
        properties = "aifilm.cors.allowed-origins=https://aifilm.life, http://localhost:3000")
@AutoConfigureMockMvc(addFilters = false)
class CorsConfigTest {

    private static final String ALLOWED_ORIGIN = "https://aifilm.life";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 허용된_출처의_사전_요청_시_허용_출처와_메서드를_응답한다() throws Exception {
        mockMvc.perform(options("/test/cors")
                        .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpectAll(
                        status().isOk(),
                        header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN),
                        header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")),
                        header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void 목록에서_공백_뒤에_오는_출처의_사전_요청도_허용한다() throws Exception {
        mockMvc.perform(options("/test/cors")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpectAll(
                        status().isOk(),
                        header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
    }

    @Test
    void 허용되지_않은_출처의_사전_요청_시_403_FORBIDDEN을_응답한다() throws Exception {
        mockMvc.perform(options("/test/cors")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpectAll(
                        status().isForbidden(),
                        header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void 허용된_출처의_GET_요청_시_허용_출처_헤더를_응답한다() throws Exception {
        mockMvc.perform(get("/test/cors").header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN))
                .andExpectAll(
                        status().isOk(),
                        header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN));
    }

    @Test
    void Origin_헤더가_없으면_허용_출처_헤더_없이_200_OK를_응답한다() throws Exception {
        mockMvc.perform(get("/test/cors"))
                .andExpectAll(
                        status().isOk(),
                        header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

}
