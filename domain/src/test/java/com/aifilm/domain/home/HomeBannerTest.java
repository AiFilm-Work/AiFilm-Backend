package com.aifilm.domain.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HomeBannerTest {

    private static final LocalDateTime OCT_1 = LocalDateTime.of(2026, 10, 1, 0, 0);
    private static final LocalDateTime OCT_31 = LocalDateTime.of(2026, 10, 31, 0, 0);

    private static HomeBanner.HomeBannerBuilder validBanner() {
        return HomeBanner.builder()
                .movieId(1L)
                .displayOrder(1);
    }

    @Test
    void 기본_배너는_활성_상태이며_처음_10초를_미리보기로_사용한다() {
        HomeBanner banner = validBanner().build();

        assertThat(banner.getStartSeconds()).isZero();
        assertThat(banner.getPreviewDurationSeconds()).isEqualTo(10);
        assertThat(banner.isActive()).isTrue();
        assertThat(banner.getStartsAt()).isNull();
        assertThat(banner.getEndsAt()).isNull();
    }

    @Test
    void 배너_생성_시_지정한_미리보기_구간과_활성_여부_및_노출_기간이_적용된다() {
        HomeBanner banner = validBanner()
                .startSeconds(20)
                .previewDurationSeconds(15)
                .active(false)
                .startsAt(OCT_1)
                .endsAt(OCT_31)
                .build();

        assertThat(banner.getStartSeconds()).isEqualTo(20);
        assertThat(banner.getPreviewDurationSeconds()).isEqualTo(15);
        assertThat(banner.isActive()).isFalse();
        assertThat(banner.getStartsAt()).isEqualTo(OCT_1);
        assertThat(banner.getEndsAt()).isEqualTo(OCT_31);
    }

    @Test
    void 영화_ID가_없으면_배너_생성에_실패한다() {
        assertThatThrownBy(() -> validBanner().movieId(null).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 노출_순서가_1보다_작으면_배너_생성에_실패한다(int displayOrder) {
        assertThatThrownBy(() -> validBanner().displayOrder(displayOrder).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 미리보기_시작_위치가_음수이면_배너_생성에_실패한다() {
        assertThatThrownBy(() -> validBanner().startSeconds(-1).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void 미리보기_길이가_0초_이하이면_배너_생성에_실패한다(int previewDurationSeconds) {
        assertThatThrownBy(() -> validBanner().previewDurationSeconds(previewDurationSeconds).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 노출_종료_시각이_시작_시각보다_늦지_않으면_배너_생성에_실패한다() {
        assertThatThrownBy(() -> validBanner().startsAt(OCT_31).endsAt(OCT_31).build())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> validBanner().startsAt(OCT_31).endsAt(OCT_1).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 배너_노출_시작이나_종료_시각만_지정해도_생성할_수_있다() {
        assertThat(validBanner().startsAt(OCT_1).build().getEndsAt()).isNull();
        assertThat(validBanner().endsAt(OCT_31).build().getStartsAt()).isNull();
    }

}
