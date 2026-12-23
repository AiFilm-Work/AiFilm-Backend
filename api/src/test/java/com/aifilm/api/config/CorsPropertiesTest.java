package com.aifilm.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CorsPropertiesTest {

    @Test
    void 허용_출처를_설정하지_않으면_빈_목록을_반환한다() {
        assertThat(new CorsProperties(null).allowedOrigins()).isEmpty();
    }

    @Test
    void 허용_출처에서_빈_항목을_제외하고_앞뒤_공백을_제거한다() {
        CorsProperties properties = new CorsProperties(List.of("", " https://aifilm.life ", "  "));

        assertThat(properties.allowedOrigins()).containsExactly("https://aifilm.life");
    }

}
