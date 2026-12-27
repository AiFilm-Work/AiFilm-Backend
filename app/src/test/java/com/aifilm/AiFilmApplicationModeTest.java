package com.aifilm;

import static org.assertj.core.api.Assertions.assertThat;

import com.aifilm.api.ApiModuleConfig;
import com.aifilm.api.ApiScanMarker;
import com.aifilm.support.IntegrationTest;
import com.aifilm.worker.WorkerModuleConfig;
import com.aifilm.worker.WorkerScanMarker;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

// 실행 모드 스위치(aifilm.api.enabled, aifilm.worker.enabled) 조합에 따라 api·worker 모듈의 빈이 등록되는지 검증한다.
// 모듈마다 진입 설정 클래스와, 그 모듈 패키지 스캔으로만 등록되는 테스트 전용 마커 빈이 함께 켜지고 꺼지는지 확인한다.
@IntegrationTest
class AiFilmApplicationModeTest {

    @Nested
    class 모듈_활성화_여부를_지정하지_않았을_때 {

        @Autowired
        private ApplicationContext context;

        @Test
        void 기본값으로_API와_Worker가_모두_활성화된다() {
            assertModule(context, ApiModuleConfig.class, ApiScanMarker.class, true);
            assertModule(context, WorkerModuleConfig.class, WorkerScanMarker.class, true);
        }
    }

    @Nested
    @TestPropertySource(properties = {"aifilm.api.enabled=true", "aifilm.worker.enabled=true"})
    class API와_Worker를_모두_활성화했을_때 {

        @Autowired
        private ApplicationContext context;

        @Test
        void 두_모듈의_빈이_모두_등록된다() {
            assertModule(context, ApiModuleConfig.class, ApiScanMarker.class, true);
            assertModule(context, WorkerModuleConfig.class, WorkerScanMarker.class, true);
        }
    }

    @Nested
    @TestPropertySource(properties = {"aifilm.api.enabled=true", "aifilm.worker.enabled=false"})
    class API만_활성화했을_때 {

        @Autowired
        private ApplicationContext context;

        @Test
        void API_빈만_등록되고_Worker_빈은_등록되지_않는다() {
            assertModule(context, ApiModuleConfig.class, ApiScanMarker.class, true);
            assertModule(context, WorkerModuleConfig.class, WorkerScanMarker.class, false);
        }
    }

    @Nested
    @TestPropertySource(properties = {"aifilm.api.enabled=false", "aifilm.worker.enabled=true"})
    class Worker만_활성화했을_때 {

        @Autowired
        private ApplicationContext context;

        @Test
        void Worker_빈만_등록되고_API_빈은_등록되지_않는다() {
            assertModule(context, ApiModuleConfig.class, ApiScanMarker.class, false);
            assertModule(context, WorkerModuleConfig.class, WorkerScanMarker.class, true);
        }
    }

    private static void assertModule(ApplicationContext context, Class<?> moduleConfig, Class<?> scanMarker,
            boolean enabled) {
        assertThat(hasBean(context, moduleConfig)).as("%s 등록 여부", moduleConfig.getSimpleName()).isEqualTo(enabled);
        assertThat(hasBean(context, scanMarker)).as("%s 등록 여부", scanMarker.getSimpleName()).isEqualTo(enabled);
    }

    private static boolean hasBean(ApplicationContext context, Class<?> type) {
        return context.getBeanNamesForType(type).length > 0;
    }

}
