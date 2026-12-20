package com.aifilm.domain.movie;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MovieDetailTest {

    private static final LocalDateTime APPROVED_AT = LocalDateTime.of(2026, 10, 20, 12, 0);

    @ParameterizedTest
    @CsvSource({
            "ACTIVE, AVAILABLE, true",
            "HIDDEN, AVAILABLE, false",
            "UNAVAILABLE, AVAILABLE, false",
            "ACTIVE, UNAVAILABLE, false"
    })
    void 노출_중이고_재생_가능한_영화만_상영할_수_있다(ScreeningStatus screeningStatus,
            AvailabilityStatus availabilityStatus, boolean expected) {
        assertThat(detail(screeningStatus, availabilityStatus).isScreenable()).isEqualTo(expected);
    }

    @Test
    void 승인_후_7일_직전까지_NEW이고_7일이_되면_NEW가_아니다() {
        MovieDetail detail = detail(ScreeningStatus.ACTIVE, AvailabilityStatus.AVAILABLE);

        assertThat(detail.isNewAt(APPROVED_AT)).isTrue();
        assertThat(detail.isNewAt(APPROVED_AT.plusDays(7).minusSeconds(1))).isTrue();
        assertThat(detail.isNewAt(APPROVED_AT.plusDays(7))).isFalse();
    }

    private static MovieDetail detail(ScreeningStatus screeningStatus, AvailabilityStatus availabilityStatus) {
        return new MovieDetail(1L, "네온 메모리", "짧은 소개", null, "https://example.com/1.jpg", "abc123",
                "AI 스튜디오", 600, null, APPROVED_AT, BigDecimal.ZERO, 0, 0, screeningStatus, availabilityStatus);
    }

}
