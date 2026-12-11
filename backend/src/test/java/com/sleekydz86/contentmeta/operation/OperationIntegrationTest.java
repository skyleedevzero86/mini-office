package com.sleekydz86.contentmeta.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.operation.application.BatchJob;
import com.sleekydz86.contentmeta.operation.application.BatchOutcome;
import com.sleekydz86.contentmeta.operation.application.BatchRunner;
import com.sleekydz86.contentmeta.operation.application.OperationService;
import com.sleekydz86.contentmeta.operation.application.QualityReport;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OperationIntegrationTest extends IntegrationTestSupport {

    @Autowired
    OperationService operationService;

    @Autowired
    BatchRunner batchRunner;

    @AfterEach
    void restoreSla() {
        jdbc.update("UPDATE batch_job SET max_minutes = 30 WHERE job_name = 'QUALITY_CHECK'");
    }

    @Test
    @DisplayName("깨끗하게 이관하면 HIGH 규칙은 모두 통과한다")
    void cleanMigrationPassesQuality() {
        // given
        backfillAll();

        // when
        QualityReport report = operationService.qualityCheck();

        // then
        assertTrue(report.outcome().success());
        assertEquals(0, report.failedRules());
        assertEquals(10, report.rules().size());
    }

    @Test
    @DisplayName("깨진 IMDB ID, 빠진 회차, 멈춘 동기화를 넣으면 DQ001·DQ006·DQ009가 FAIL이다")
    void brokenDataFailsRules() {
        // given
        backfillAll();
        int titleId = count("SELECT MIN(title_id) FROM content_title WHERE title_type = 'MOVIE'");
        jdbc.update("INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method) "
                + "VALUES ('TITLE', ?, 'IMDB', 'tt12', 'LEGACY')", titleId);
        jdbc.update("DELETE FROM content_episode WHERE episode_no = 5 AND season_id = (SELECT MIN(season_id) FROM content_season)");
        jdbc.update("INSERT INTO legacy_change_log (source_table, source_seq, operation, changed_at) "
                + "VALUES ('movies', 1, 'U', NOW(3) - INTERVAL 30 MINUTE)");

        // when
        QualityReport report = operationService.qualityCheck();

        // then
        assertEquals(3, report.failedRules());
        assertEquals(Set.of("DQ001", "DQ006", "DQ009"), report.rules().stream()
                .filter(rule -> "FAIL".equals(rule.getResult())).map(rule -> rule.getRuleCode()).collect(Collectors.toSet()));
        assertEquals("TITLE:" + titleId + "=tt12", report.rules().stream()
                .filter(rule -> "DQ001".equals(rule.getRuleCode())).findFirst().orElseThrow().getSampleKeys());
    }

    @Test
    @DisplayName("시즌에 적힌 회차 수보다 들어간 회차가 적으면 시즌 회차 모자람 규칙에 잡힌다")
    void seasonShortOfEpisodes() {
        // given
        backfillAll();
        long seasonId = count("SELECT MIN(season_id) FROM content_season");
        jdbc.update("DELETE FROM content_episode WHERE season_id = ? AND episode_no = (SELECT max_no FROM (SELECT MAX(episode_no) AS max_no FROM content_episode WHERE season_id = ?) m)", seasonId, seasonId);

        // when
        QualityReport report = operationService.qualityCheck();

        // then
        var rule = report.rules().stream().filter(r -> "DQ010".equals(r.getRuleCode())).findFirst().orElseThrow();
        assertEquals("season:" + seasonId, rule.getSampleKeys());
        assertEquals("PASS", rule.getResult());
    }

    @Test
    @DisplayName("한 규칙에 문제가 많아도 점검이 실패하지 않고 예시 번호는 앞쪽 10개만 남긴다")
    void manyViolationsKeepTenSamples() {
        // given
        backfillAll();
        for (int i = 0; i < 300; i++) {
            jdbc.update("INSERT INTO content_person (person_name, name_only, origin_system, origin_key) VALUES (?, 1, 'LEGACY_NAME', ?)",
                    "점검용 인물 " + i, "점검용 인물 " + i);
        }

        // when
        QualityReport report = operationService.qualityCheck();

        // then
        assertTrue(report.outcome().success());
        String samples = report.rules().stream().filter(rule -> "DQ007".equals(rule.getRuleCode())).findFirst().orElseThrow().getSampleKeys();
        assertEquals(10, samples.split(", ").length);
    }

    @Test
    @DisplayName("같은 배치가 실행 중이면 겹쳐 돌지 않는다")
    void overlappingRunIsSkipped() {
        // given
        jdbc.update("INSERT INTO batch_job_run (job_name, worker) VALUES ('QUALITY_CHECK', 'other-server')");

        // when
        BatchOutcome outcome = operationService.qualityCheck().outcome();

        // then
        assertTrue(outcome.skipped());
        assertEquals("같은 작업이 이미 실행 중입니다.", outcome.message());
    }

    @Test
    @DisplayName("허용 시간을 넘기면 SLA 위반으로, 예외가 나면 FAILED와 사유로 남는다")
    void slaBreachAndFailureAreRecorded() {
        // given
        jdbc.update("UPDATE batch_job SET max_minutes = 0 WHERE job_name = 'QUALITY_CHECK'");

        // when
        BatchOutcome slow = batchRunner.run(BatchJob.QUALITY_CHECK, jobRunId -> {
            sleep(1_100);
            return 1;
        });

        // then
        assertTrue(slow.success());
        assertTrue(slow.slaBreached());

        // when
        BatchOutcome broken = batchRunner.run(BatchJob.QUALITY_CHECK, jobRunId -> {
            throw new IllegalStateException("외부 API 응답 없음");
        });

        // then
        assertFalse(broken.success());
        assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM batch_job_run WHERE job_run_id = ?", String.class, broken.jobRunId()));
        assertEquals("외부 API 응답 없음", jdbc.queryForObject("SELECT error_message FROM batch_job_run WHERE job_run_id = ?", String.class, broken.jobRunId()));
    }

    @Test
    @DisplayName("동기화 배치는 쌓인 변경을 모두 반영하고 처리 건수를 남긴다")
    void syncBatchAppliesAllChanges() {
        // given
        backfillAll();
        jdbc.update("UPDATE movies SET movie_content = '줄거리 수정' WHERE movie_seq IN (1, 2, 3)");

        // when
        BatchOutcome outcome = operationService.syncLegacyChanges();

        // then
        assertTrue(outcome.success());
        assertEquals(3, outcome.processed());
        assertEquals(0, count("SELECT COUNT(*) FROM legacy_change_log WHERE applied_run_id IS NULL"));
        assertEquals("OK", operationService.slaFreshness().stream()
                .filter(row -> "LEGACY_SYNC".equals(row.getJobName())).findFirst().orElseThrow().getFreshness());
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
