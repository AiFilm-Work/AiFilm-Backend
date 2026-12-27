package com.aifilm.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

// api 모듈의 @WebMvcTest가 테스트 전용 설정(ApiTestApplication)으로 뜨는지 검증한다.
// 컨트롤러 문서화 테스트의 기반이므로, DB(DataSource, JPA) 없이 웹 계층만 올라오는지도 함께 확인한다.
// 확인 대상은 테스트 설정과 자동 설정이라 컨트롤러는 올리지 않는다. (컨트롤러는 각 테스트가 controllers로 지정한다)
@WebMvcTest(useDefaultFilters = false)
class ApiWebMvcTestConfigurationTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 웹_테스트_설정으로_MockMvc를_사용할_수_있다() {
        assertThat(context.getBeanNamesForType(ApiTestApplication.class)).isNotEmpty();
        assertThat(mockMvc).isNotNull();
    }

    @Test
    void 웹_슬라이스에는_DataSource와_EntityManagerFactory가_등록되지_않는다() {
        assertThat(context.getBeanNamesForType(DataSource.class)).isEmpty();
        assertThat(context.getBeanNamesForType(EntityManagerFactory.class)).isEmpty();
    }

}
