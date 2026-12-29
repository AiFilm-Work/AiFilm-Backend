package com.aifilm;

import static org.assertj.core.api.Assertions.assertThat;

import com.aifilm.support.IntegrationTest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

// 앱이 뜰 때 Flyway가 실행되어 테스트 MySQL 컨테이너에 migration이 적용되는지 확인한다.
// app은 infra에 컴파일 의존이 없으므로 Flyway API 대신 JDBC 메타데이터로 확인한다.
@IntegrationTest
class FlywayMigrationTest {

    @Autowired
    private DataSource dataSource;

    @ParameterizedTest
    @ValueSource(strings = {"flyway_schema_history", "genre", "movie", "movie_genre", "home_banner_movie",
            "youtube_movie_source"})
    void Flyway_마이그레이션으로_스키마_이력과_서비스_테이블이_생성된다(String tableName) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                ResultSet tables = connection.getMetaData()
                        .getTables(connection.getCatalog(), null, tableName, new String[]{"TABLE"})) {
            assertThat(tables.next()).isTrue();
        }
    }

    @Test
    void 기본_장르가_지정된_ID로_저장된다() throws SQLException {
        Map<Long, String> genres = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT id, name FROM genre WHERE id <= 7 ORDER BY id")) {
            while (rows.next()) {
                genres.put(rows.getLong("id"), rows.getString("name"));
            }
        }

        assertThat(genres).containsExactly(
                Map.entry(1L, "SF"),
                Map.entry(2L, "공포"),
                Map.entry(3L, "드라마"),
                Map.entry(4L, "판타지"),
                Map.entry(5L, "로맨스"),
                Map.entry(6L, "코미디"),
                Map.entry(7L, "애니메이션"));
    }

    @Test
    void 통합_테스트_DB에는_로컬_샘플_영화가_저장되지_않는다() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(
                        "SELECT COUNT(*) FROM movie WHERE youtube_video_id LIKE 'local-sample-%'")) {
            rows.next();
            assertThat(rows.getLong(1)).isZero();
        }
    }

    // 컬럼 순서가 바뀌면 정렬에 인덱스를 쓰지 못하므로 이름뿐 아니라 순서까지 확인한다
    @Test
    void YouTube_재생_상태를_포함한_홈_정렬_인덱스의_컬럼_순서가_일치한다() throws SQLException {
        assertThat(indexColumns("movie", "idx_movie_screening_availability_approved_at"))
                .containsExactly("screening_status", "youtube_availability_status", "approved_at");
        assertThat(indexColumns("movie", "idx_movie_screening_availability_rating"))
                .containsExactly("screening_status", "youtube_availability_status", "average_rating", "review_count",
                        "approved_at");
    }

    // 출처와 무관한 재생 가능 여부(availability_status)로 홈 섹션을 거르는 인덱스. 구조는 V4 인덱스와 같다
    @Test
    void 공통_재생_상태를_포함한_홈_정렬_인덱스의_컬럼_순서가_일치한다() throws SQLException {
        assertThat(indexColumns("movie", "idx_movie_screening_availability_status_approved_at"))
                .containsExactly("screening_status", "availability_status", "approved_at");
        assertThat(indexColumns("movie", "idx_movie_screening_availability_status_rating"))
                .containsExactly("screening_status", "availability_status", "average_rating", "review_count",
                        "approved_at");
    }

    @Test
    void 세션_일괄_폐기용_Refresh_Token_인덱스는_login_session_id_하나로_구성된다() throws SQLException {
        // when & then
        assertThat(indexColumns("refresh_token", "idx_refresh_token_login_session_id"))
                .containsExactly("login_session_id");
    }

    private List<String> indexColumns(String tableName, String indexName) throws SQLException {
        List<String> columns = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT column_name
                        FROM information_schema.statistics
                        WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?
                        ORDER BY seq_in_index
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, indexName);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    columns.add(rows.getString(1));
                }
            }
        }
        return columns;
    }

}
