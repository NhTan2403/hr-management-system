package vn.stu.mvp.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

/** Baseline cho cơ sở dữ liệu cũ: không dùng CREATE TABLE ... SELECT (TiDB không hỗ trợ). */
class FlywayBaselineConfigTest {

    private static JdbcDataSource dataSource(String name) {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + name + ";MODE=MySQL;NON_KEYWORDS=YEAR,MONTH;DB_CLOSE_DELAY=-1");
        return ds;
    }

    private static int count(Connection c, String sql) throws Exception {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static boolean historyExists(Connection c) throws Exception {
        return count(c, "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = 'flyway_schema_history'") == 1;
    }

    @Test
    void oldDatabaseGetsBaselineOnceAndKeepsData() throws Exception {
        JdbcDataSource ds = dataSource("baseline_old");
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE users (id BIGINT PRIMARY KEY)");
            st.execute("INSERT INTO users VALUES (1)");
        }

        FlywayBaselineConfig.baselineExistingDatabase(ds);
        FlywayBaselineConfig.baselineExistingDatabase(ds); // lần khởi động sau: bảng lịch sử đã có, không làm gì

        try (Connection c = ds.getConnection()) {
            assertThat(count(c, "SELECT COUNT(*) FROM flyway_schema_history")).isEqualTo(1);
            assertThat(count(c, "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND type = 'BASELINE' AND success")).isEqualTo(1);
            assertThat(count(c, "SELECT COUNT(*) FROM users")).isEqualTo(1);
        }
    }

    @Test
    void emptyHistoryTableLeftByAnInterruptedRunGetsTheBaselineRow() throws Exception {
        JdbcDataSource ds = dataSource("baseline_interrupted");
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE users (id BIGINT PRIMARY KEY)");
        }
        FlywayBaselineConfig.baselineExistingDatabase(ds);
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute("DELETE FROM flyway_schema_history");
        }
        FlywayBaselineConfig.baselineExistingDatabase(ds);
        try (Connection c = ds.getConnection()) {
            assertThat(count(c, "SELECT COUNT(*) FROM flyway_schema_history WHERE type = 'BASELINE'")).isEqualTo(1);
        }
    }

    @Test
    void emptyDatabaseIsLeftForFlyway() throws Exception {
        JdbcDataSource ds = dataSource("baseline_empty");
        FlywayBaselineConfig.baselineExistingDatabase(ds);
        try (Connection c = ds.getConnection()) {
            assertThat(historyExists(c)).isFalse();
        }
    }
}
