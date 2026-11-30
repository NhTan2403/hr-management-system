package vn.stu.mvp.common;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Baseline cho cơ sở dữ liệu tạo từ trước khi dùng Flyway (bản 2.1.0 trở về trước, bảng do Hibernate tạo).
 *
 * Tính năng baseline-on-migrate của Flyway tạo bảng lịch sử bằng lệnh {@code CREATE TABLE ... SELECT},
 * mà TiDB (cơ sở dữ liệu trên host) không hỗ trợ. Vì vậy ở đây tự tạo bảng {@code flyway_schema_history}
 * bằng lệnh CREATE TABLE thường và ghi dòng baseline version 1, rồi mới cho Flyway chạy các migration còn lại.
 * Chỉ làm khi cơ sở dữ liệu đã có bảng {@code users} mà chưa có bảng lịch sử (hoặc bảng lịch sử còn rỗng do một lần
 * chạy bị dừng giữa chừng); các trường hợp khác để Flyway tự xử lý.
 */
@Configuration
public class FlywayBaselineConfig {

    private static final Logger log = LoggerFactory.getLogger(FlywayBaselineConfig.class);

    static final String HISTORY_TABLE = "flyway_schema_history";

    /** Cùng cấu trúc bảng lịch sử mà Flyway tạo trên MySQL. */
    private static final String CREATE_HISTORY = """
            CREATE TABLE flyway_schema_history (
              installed_rank INT NOT NULL,
              version VARCHAR(50),
              description VARCHAR(200) NOT NULL,
              type VARCHAR(20) NOT NULL,
              script VARCHAR(1000) NOT NULL,
              checksum INT,
              installed_by VARCHAR(100) NOT NULL,
              installed_on TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
              execution_time INT NOT NULL,
              success BOOL NOT NULL,
              CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank)
            )""";
    private static final String CREATE_HISTORY_INDEX =
            "CREATE INDEX flyway_schema_history_s_idx ON flyway_schema_history (success)";
    private static final String INSERT_BASELINE = """
            INSERT INTO flyway_schema_history
              (installed_rank, version, description, type, script, checksum, installed_by, execution_time, success)
            VALUES (1, '1', '<< Flyway Baseline >>', 'BASELINE', '<< Flyway Baseline >>', NULL, 'baseline', 0, TRUE)""";

    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy() {
        return flyway -> {
            baselineExistingDatabase(flyway.getConfiguration().getDataSource());
            flyway.migrate();
        };
    }

    static void baselineExistingDatabase(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            if (!hasTable(connection, "users")) {
                return;
            }
            try (Statement statement = connection.createStatement()) {
                if (hasTable(connection, HISTORY_TABLE)) {
                    try (ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM flyway_schema_history")) {
                        rows.next();
                        if (rows.getInt(1) > 0) return;
                    }
                } else {
                    statement.execute(CREATE_HISTORY);
                    statement.execute(CREATE_HISTORY_INDEX);
                }
                statement.executeUpdate(INSERT_BASELINE);
            }
            log.info("Cơ sở dữ liệu đã có bảng từ trước: đã tạo {} và đánh dấu baseline version 1", HISTORY_TABLE);
        } catch (SQLException e) {
            throw new IllegalStateException("Không tạo được bảng lịch sử Flyway cho cơ sở dữ liệu cũ", e);
        }
    }

    private static boolean hasTable(Connection connection, String name) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        for (String candidate : new String[] {name, name.toUpperCase()}) {
            try (ResultSet tables = meta.getTables(connection.getCatalog(), connection.getSchema(), candidate,
                    new String[] {"TABLE"})) {
                if (tables.next()) return true;
            }
        }
        return false;
    }
}
