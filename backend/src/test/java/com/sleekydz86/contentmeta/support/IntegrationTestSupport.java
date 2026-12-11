package com.sleekydz86.contentmeta.support;

import com.sleekydz86.contentmeta.migration.application.MigrationService;
import com.sleekydz86.contentmeta.migration.application.ReadSourceSwitch;
import com.sleekydz86.contentmeta.migration.domain.MigrationMode;
import com.sleekydz86.contentmeta.migration.domain.ReadSource;
import com.sleekydz86.contentmeta.migration.domain.VerifyResult;
import com.sleekydz86.contentmeta.migration.infrastructure.MigrationRunRow;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    private static final List<String> RESET_TABLES = List.of(
            "content_person_match", "content_person_work", "content_tmdb_relation", "content_tmdb_episode_credit", "content_tmdb_credit", "content_episode", "content_season", "content_credit", "content_person", "content_localization",
            "content_title_region", "content_title_country", "content_title_genre", "content_external_id", "content_title",
            "migration_issue", "migration_work_key", "migration_verify", "migration_run", "legacy_change_log",
            "dq_result", "batch_job_run", "operator_token", "work_log", "movies", "MergedTVShow", "cartoon_video");

    protected static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0.40")
            .withDatabaseName("content_meta")
            .withUsername("app")
            .withPassword("app")
            .withCommand("--log-bin-trust-function-creators=1", "--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci");

    static {
        MYSQL.start();
    }

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected MigrationService migrationService;

    @Autowired
    protected ReadSourceSwitch readSourceSwitch;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String separator = MYSQL.getJdbcUrl().contains("?") ? "&" : "?";
        registry.add("spring.datasource.url", () -> MYSQL.getJdbcUrl() + separator + "serverTimezone=Asia/Seoul&characterEncoding=UTF-8");
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.flyway.locations", () -> "classpath:db/legacy,classpath:db/migration");
        registry.add("spring.web.locale", () -> "ko_KR");
        registry.add("spring.web.locale-resolver", () -> "fixed");
        registry.add("mybatis.mapper-locations", () -> "classpath:mapper/**/*.xml");
        registry.add("mybatis.configuration.map-underscore-to-camel-case", () -> "true");
        registry.add("mybatis.configuration.local-cache-scope", () -> "statement");
        registry.add("mybatis.configuration.default-statement-timeout", () -> "120");
        registry.add("app.batch.enabled", () -> "false");
        registry.add("app.admin-token", () -> "test-admin-token");
    }

    @BeforeEach
    void resetDatabase() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                for (String table : RESET_TABLES) {
                    statement.execute("TRUNCATE TABLE " + table);
                }
                statement.execute("SET FOREIGN_KEY_CHECKS = 1");
            }
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/legacy/V0_2__insert_legacy_sample.sql"));
            try (Statement statement = connection.createStatement()) {
                statement.execute("TRUNCATE TABLE legacy_change_log");
            }
            return null;
        });
        readSourceSwitch.switchTo(ReadSource.LEGACY);
    }

    protected int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    protected long newRun(MigrationMode mode) {
        return newRun(mode, 500);
    }

    protected long newRun(MigrationMode mode, int batchSize) {
        return migrationService.createRun(mode, "테스트 " + mode.name(), batchSize).getRunId();
    }

    protected MigrationRunRow backfillAll() {
        return backfillAll(500);
    }

    protected MigrationRunRow backfillAll(int batchSize) {
        long runId = newRun(MigrationMode.BACKFILL, batchSize);
        migrationService.backfill(runId, 1000, 0);
        return migrationService.run(runId);
    }

    protected VerifyResult verifyNow() {
        return migrationService.verify(newRun(MigrationMode.VERIFY));
    }

    protected void openNewReadSource() {
        backfillAll();
        verifyNow();
        readSourceSwitch.switchTo(ReadSource.NEW);
    }
}
