package com.aifilm.infra.mysql.genre;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.aifilm.domain.genre.Genre;
import com.aifilm.domain.genre.GenreRepository;
import com.aifilm.domain.genre.MovieGenre;
import com.aifilm.infra.support.MovieFixture;
import com.aifilm.infra.support.RepositoryTest;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@RepositoryTest
@Import(GenreRepositoryImpl.class)
class GenreRepositoryTest {

    private static final LocalDateTime APPROVED_AT = LocalDateTime.of(2026, 10, 20, 12, 0);

    @Autowired
    private GenreRepository genreRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void 기본_장르를_ID_순으로_조회한다() {
        List<Genre> genres = genreRepository.findAllOrderById();

        assertThat(genres).extracting(Genre::getId, Genre::getName)
                .containsExactly(
                        tuple(1L, "SF"),
                        tuple(2L, "공포"),
                        tuple(3L, "드라마"),
                        tuple(4L, "판타지"),
                        tuple(5L, "로맨스"),
                        tuple(6L, "코미디"),
                        tuple(7L, "애니메이션"));
    }

    @Test
    void 새_장르는_기본_장르보다_큰_ID로_저장된다() {
        Genre saved = genreRepository.save(new Genre("다큐멘터리", null));

        assertThat(saved.getId()).isGreaterThan(7L);
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void 여러_영화의_장르를_영화_ID와_장르_ID_순으로_조회한다() {
        Long first = entityManager.persistAndFlush(MovieFixture.movie("genre-1", APPROVED_AT, 3L, 1L)).getId();
        Long second = entityManager.persistAndFlush(MovieFixture.movie("genre-2", APPROVED_AT, 2L)).getId();
        entityManager.persistAndFlush(MovieFixture.movie("genre-not-requested", APPROVED_AT, 4L));

        assertThat(genreRepository.findByMovieIds(List.of(first, second)))
                .containsExactly(
                        new MovieGenre(first, 1L, "SF"),
                        new MovieGenre(first, 3L, "드라마"),
                        new MovieGenre(second, 2L, "공포"));
    }

    @Test
    void 영화_ID_목록이_비어_있으면_빈_목록을_반환한다() {
        assertThat(genreRepository.findByMovieIds(List.of())).isEmpty();
    }

}
