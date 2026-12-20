package com.aifilm.infra.mysql.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aifilm.domain.home.HomeBanner;
import com.aifilm.domain.home.HomeBannerRepository;
import com.aifilm.domain.home.VisibleHomeBanner;
import com.aifilm.domain.movie.AvailabilityStatus;
import com.aifilm.domain.movie.ScreeningStatus;
import com.aifilm.infra.support.MovieFixture;
import com.aifilm.infra.support.RepositoryTest;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@RepositoryTest
@Import(HomeBannerRepositoryImpl.class)
class HomeBannerRepositoryTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 21, 12, 0);

    @Autowired
    private HomeBannerRepository homeBannerRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long movieId;

    @BeforeEach
    void setUp() {
        movieId = saveMovie("banner-movie");
    }

    @Test
    void 배너_저장_시_기본_미리보기_구간과_생성_및_수정_시각이_기록된다() {
        HomeBanner saved = homeBannerRepository.save(HomeBanner.builder().movieId(movieId).displayOrder(1).build());
        // 1차 캐시가 아니라 DB에서 다시 읽어 오도록 비운다
        entityManager.flush();
        entityManager.clear();

        HomeBanner found = entityManager.find(HomeBanner.class, saved.getId());

        assertThat(found.getMovieId()).isEqualTo(movieId);
        assertThat(found.getDisplayOrder()).isEqualTo(1);
        assertThat(found.getStartSeconds()).isZero();
        assertThat(found.getPreviewDurationSeconds()).isEqualTo(10);
        assertThat(found.isActive()).isTrue();
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    void 같은_영화의_배너를_중복_저장하면_실패한다() {
        homeBannerRepository.save(HomeBanner.builder().movieId(movieId).displayOrder(1).build());
        entityManager.flush();

        assertThatThrownBy(() -> {
            homeBannerRepository.save(HomeBanner.builder().movieId(movieId).displayOrder(2).build());
            entityManager.flush();
        }).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    @Test
    void 존재하지_않는_영화의_배너를_저장하면_실패한다() {
        assertThatThrownBy(() -> {
            homeBannerRepository.save(HomeBanner.builder().movieId(999_999L).displayOrder(1).build());
            entityManager.flush();
        }).hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    // 관리자 API가 생기기 전에는 운영 배너를 SQL로 넣는다. 엔티티 검증을 거치지 않아도 DB가 막는지 확인한다.
    @ParameterizedTest(name = "{5}")
    @CsvSource({
            "0, 0, 10, 2026-10-01T00:00, 2026-10-31T00:00, ck_home_banner_movie_display_order",
            "1, -1, 10, 2026-10-01T00:00, 2026-10-31T00:00, ck_home_banner_movie_start_seconds",
            "1, 0, 0, 2026-10-01T00:00, 2026-10-31T00:00, ck_home_banner_movie_preview_duration_seconds",
            "1, 0, 10, 2026-10-31T00:00, 2026-10-31T00:00, ck_home_banner_movie_period"
    })
    void 배너_설정이_유효하지_않으면_DB의_CHECK_제약_조건으로_저장에_실패한다(int displayOrder, int startSeconds, int previewDurationSeconds,
            LocalDateTime startsAt, LocalDateTime endsAt, String constraintName) {
        assertThatThrownBy(() -> entityManager.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO home_banner_movie
                            (movie_id, display_order, start_seconds, preview_duration_seconds, starts_at, ends_at)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """)
                .setParameter(1, movieId)
                .setParameter(2, displayOrder)
                .setParameter(3, startSeconds)
                .setParameter(4, previewDurationSeconds)
                .setParameter(5, startsAt)
                .setParameter(6, endsAt)
                .executeUpdate())
                .rootCause()
                .hasMessageContaining(constraintName);
    }

    @Test
    void 노출_중인_배너를_노출_순으로_조회하고_동순위에서는_먼저_생성한_배너가_앞선다() {
        Long second = saveBanner(banner(saveMovie("order-2"), 2));
        // 노출 시작 시각은 포함한다
        Long first = saveBanner(banner(saveMovie("order-1"), 1).startsAt(NOW).endsAt(NOW.plusDays(1)));
        Long sameOrderLater = saveBanner(banner(saveMovie("order-2-later"), 2).endsAt(NOW.plusSeconds(1)));
        saveBanner(banner(saveMovie("inactive"), 1).active(false));
        saveBanner(banner(saveMovie("not-started"), 1).startsAt(NOW.plusSeconds(1)));
        // 노출 종료 시각은 포함하지 않는다
        saveBanner(banner(saveMovie("ended"), 1).endsAt(NOW));
        Long hiddenMovie = saveMovie("hidden-movie");
        saveBanner(banner(hiddenMovie, 1));
        MovieFixture.changeStatus(entityManager, hiddenMovie, ScreeningStatus.HIDDEN,
                AvailabilityStatus.AVAILABLE);
        Long unavailableMovie = saveMovie("unavailable-movie");
        saveBanner(banner(unavailableMovie, 1));
        MovieFixture.changeStatus(entityManager, unavailableMovie, ScreeningStatus.ACTIVE,
                AvailabilityStatus.UNAVAILABLE);

        assertThat(homeBannerRepository.findVisible(NOW))
                .extracting(VisibleHomeBanner::bannerId)
                .containsExactly(first, second, sameOrderLater);
    }

    @Test
    void 배너_조회_시_영화_정보와_미리보기_구간을_함께_반환한다() {
        saveBanner(banner(movieId, 1).startSeconds(20).previewDurationSeconds(15));

        VisibleHomeBanner banner = homeBannerRepository.findVisible(NOW).getFirst();

        assertThat(banner.movieId()).isEqualTo(movieId);
        assertThat(banner.title()).isEqualTo("영화 banner-movie");
        assertThat(banner.description()).isEqualTo("짧은 소개");
        assertThat(banner.thumbnailUrl()).isEqualTo("https://example.com/banner-movie.jpg");
        assertThat(banner.youtubeVideoId()).isEqualTo("banner-movie");
        assertThat(banner.averageRating()).isEqualByComparingTo("0");
        assertThat(banner.reviewCount()).isZero();
        assertThat(banner.startSeconds()).isEqualTo(20);
        assertThat(banner.previewDurationSeconds()).isEqualTo(15);
    }

    private Long saveMovie(String key) {
        return MovieFixture.saveWithYoutube(entityManager, key, LocalDateTime.of(2026, 10, 20, 12, 0), 1L);
    }

    private static HomeBanner.HomeBannerBuilder banner(Long movieId, int displayOrder) {
        return HomeBanner.builder().movieId(movieId).displayOrder(displayOrder);
    }

    private Long saveBanner(HomeBanner.HomeBannerBuilder banner) {
        return homeBannerRepository.save(banner.build()).getId();
    }

}
