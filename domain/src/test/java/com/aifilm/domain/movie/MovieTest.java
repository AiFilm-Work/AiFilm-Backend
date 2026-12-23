package com.aifilm.domain.movie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MovieTest {

    private static Movie.MovieBuilder validMovie() {
        return Movie.builder()
                .thumbnailUrl("https://example.com/neon-memory.jpg")
                .title("네온 메모리")
                .shortDescription("기억은 사라져도, 사랑은 남는다.")
                .runningTimeSeconds(766)
                .approvedAt(LocalDateTime.of(2026, 10, 20, 12, 0))
                .genreIds(Set.of(1L, 3L));
    }

    @Test
    void 새_영화는_노출과_재생이_가능하고_평점과_리뷰_수와_조회수는_0이다() {
        Movie movie = validMovie().build();

        assertThat(movie.getScreeningStatus()).isEqualTo(ScreeningStatus.ACTIVE);
        assertThat(movie.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        assertThat(movie.getAverageRating()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(movie.getReviewCount()).isZero();
        assertThat(movie.getTotalViewCount()).isZero();
        assertThat(movie.getGenreIds()).containsExactlyInAnyOrder(1L, 3L);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 러닝타임이_0초_이하이면_영화_생성에_실패한다(int runningTimeSeconds) {
        assertThatThrownBy(() -> validMovie().runningTimeSeconds(runningTimeSeconds).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void 제목이나_썸네일_URL이_누락되거나_공백이면_영화_생성에_실패한다(String blank) {
        assertThatThrownBy(() -> validMovie().thumbnailUrl(blank).build())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> validMovie().title(blank).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 승인_시각이_없으면_영화_생성에_실패한다() {
        assertThatThrownBy(() -> validMovie().approvedAt(null).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

}
