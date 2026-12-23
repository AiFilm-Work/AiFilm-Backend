package com.aifilm.api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.RestDocsMockMvcConfigurationCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.restdocs.mockmvc.MockMvcRestDocumentationConfigurer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RestController;

@ControllerTest(controllers = TestPingController.class)
class ControllerTestConfigurationTest {

    private static final String FILTER_HEADER = "X-Test-Filter";

    @Autowired
    private ApplicationContext context;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void REST_Docs_설정_빈이_등록된다() {
        assertThat(context.getBeanNamesForType(MockMvcRestDocumentationConfigurer.class)).isNotEmpty();
    }

    @Test
    void REST_Docs의_JSON_출력_형식_설정_빈이_등록된다() {
        assertThat(context.getBeanNamesForType(RestDocsMockMvcConfigurationCustomizer.class)).isNotEmpty();
    }

    @Test
    void 웹_슬라이스에는_지정한_컨트롤러만_등록된다() {
        assertThat(context.getBeansWithAnnotation(RestController.class).values())
                .singleElement()
                .isInstanceOf(TestPingController.class);
    }

    @Test
    void MockMvc_요청에_서블릿_필터가_적용되지_않는다() throws Exception {
        mockMvc.perform(get("/test/ping"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(FILTER_HEADER));
    }

    // 적용되면 응답에 헤더를 남기는 필터
    @TestConfiguration
    static class HeaderFilterConfig {

        @Bean
        Filter headerFilter() {
            return (request, response, chain) -> {
                ((HttpServletResponse) response).setHeader(FILTER_HEADER, "applied");
                chain.doFilter(request, response);
            };
        }

    }

}
