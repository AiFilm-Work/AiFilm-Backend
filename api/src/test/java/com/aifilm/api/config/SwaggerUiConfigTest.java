package com.aifilm.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.DigestUtils;

// 컨트롤러 없이 Swagger UI 리소스 설정만 올린다. 컨트롤러가 늘어나도 이 테스트는 영향을 받지 않는다.
@WebMvcTest(useDefaultFilters = false)
@AutoConfigureMockMvc(addFilters = false)
@Import(SwaggerUiConfig.class)
class SwaggerUiConfigTest {

    private static final String INITIALIZER = "/static/swagger-ui/swagger-initializer.js";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void Swagger_UI_페이지_요청_시_스크립트_경로가_포함된_HTML을_응답한다() throws Exception {
        String page = mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(page).contains("/static/swagger-ui/swagger-ui-bundle.js");
    }

    @Test
    void Swagger_UI_정적_리소스_요청_시_200_OK를_응답한다() throws Exception {
        mockMvc.perform(get("/static/swagger-ui/swagger-ui-bundle.js"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/static/swagger-ui/swagger-ui.css"))
                .andExpect(status().isOk());
    }

    @Test
    void Swagger_UI는_생성된_OpenAPI_명세_경로를_사용한다() throws Exception {
        String initializer = mockMvc.perform(get("/static/swagger-ui/swagger-initializer.js"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(initializer).contains("url: \"/static/swagger-ui/openapi3.yaml\"");
    }

    @Test
    void Swagger_UI_파일_응답에_no_cache와_ETag를_포함하고_Last_Modified는_제외한다() throws Exception {
        for (String path : new String[]{"/swagger-ui.html", INITIALIZER}) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache"))
                    .andExpect(header().exists(HttpHeaders.ETAG))
                    .andExpect(header().doesNotExist(HttpHeaders.LAST_MODIFIED));
        }
    }

    @Test
    void ETag는_파일_내용의_해시와_일치한다() throws Exception {
        String expected;
        try (InputStream content = new ClassPathResource("static/swagger-ui/swagger-initializer.js").getInputStream()) {
            expected = "\"" + DigestUtils.md5DigestAsHex(content) + "\"";
        }

        mockMvc.perform(get(INITIALIZER))
                .andExpect(header().string(HttpHeaders.ETAG, expected));
    }

    @Test
    void ETag_일치_시_304_NOT_MODIFIED를_응답한다() throws Exception {
        String etag = mockMvc.perform(get(INITIALIZER))
                .andReturn()
                .getResponse()
                .getHeader(HttpHeaders.ETAG);

        mockMvc.perform(get(INITIALIZER).header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified());
    }

    @Test
    void If_Modified_Since만_전달하면_200_OK를_응답한다() throws Exception {
        // 테스트에서는 파일 시각이 실제 시각이라, 먼 미래 시각을 보내 '그 뒤로 바뀌지 않았다'는 조건을 만든다.
        // 수정 전에는 이 요청이 304였다.
        mockMvc.perform(get(INITIALIZER).header(HttpHeaders.IF_MODIFIED_SINCE, "Fri, 31 Dec 2100 00:00:00 GMT"))
                .andExpect(status().isOk());
    }

}
