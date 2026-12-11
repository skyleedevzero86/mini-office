-- =====================================================================================
-- Flyway 마이그레이션: 시즌 회차 모자람 품질 규칙
-- 프로젝트: Content Meta Migration
-- 작성일: 2026-12-09
-- 설명: 시즌에 적힌 원본 회차 수와 들어간 회차 수를 견준다
--       TMDB에서 빠진 회차를 다 넣지 못했거나 회차를 지운 시즌이 이 규칙에 걸린다
--       품질 점검 절차를 다시 만들고 다른 규칙은 바꾸지 않는다
-- =====================================================================================

-- =====================================================================================
-- 1. 품질 규칙
-- 설명: 시즌 회차 모자람 규칙을 더한다
--       회차를 넣는 중인 시즌이 있을 수 있어 낮은 위험으로 둔다
-- =====================================================================================
INSERT INTO dq_rule (rule_code, rule_name, description, severity, threshold) VALUES
 ('DQ010', '시즌 회차 모자람', '시즌에 적힌 회차 수보다 실제로 들어간 회차가 적다. 빠진 회차 찾기로 채울 수 있다', 'LOW', 50);

DROP PROCEDURE IF EXISTS sp_run_quality_checks;

DELIMITER $$

-- =====================================================================================
-- 2. 데이터 품질 점검
-- 설명: 사용 중인 규칙을 모두 돌려 품질 결과 표에 남긴다
--       예시 번호는 규칙마다 앞쪽 10개만 남긴다
--       시즌 회차 모자람 규칙을 더하고 나머지 규칙은 바꾸지 않는다
-- =====================================================================================
CREATE PROCEDURE sp_run_quality_checks(
    IN  p_job_run_id   BIGINT,                                        -- 점검 실행 번호
    OUT o_failed_rules INT                                            -- 돌려줌 기준을 넘은 규칙 수
)
BEGIN
    DROP TEMPORARY TABLE IF EXISTS tmp_dq_violation;
    CREATE TEMPORARY TABLE tmp_dq_violation (
        rule_code VARCHAR(10)  NOT NULL,
        item_key  VARCHAR(100) NOT NULL
    );

    -- 1번 규칙은 IMDb 번호 형식이 틀린 외부 번호를 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ001', CONCAT(entity_type, ':', entity_id, '=', external_id)
      FROM content_external_id
     WHERE provider = 'IMDB'
       AND NOT ((entity_type IN ('TITLE', 'SEASON', 'EPISODE') AND external_id REGEXP '^tt[0-9]{7,}$')
             OR (entity_type = 'PERSON' AND external_id REGEXP '^nm[0-9]{7,}$'));

    -- 2번 규칙은 TMDB와 KOBIS 번호 형식이 틀린 외부 번호를 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ002', CONCAT(provider, ':', external_id)
      FROM content_external_id
     WHERE (provider LIKE 'TMDB%' AND external_id NOT REGEXP '^[0-9]+$')
        OR (provider = 'KOBIS' AND external_id NOT REGEXP '^[0-9]{8}$');

    -- 3번 규칙은 외부 번호가 없는 작품을 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ003', CONCAT('title:', ct.title_id)
      FROM content_title ct
     WHERE ct.status <> 'DELETED'
       AND NOT EXISTS (SELECT 1 FROM content_external_id e WHERE e.entity_type = 'TITLE' AND e.entity_id = ct.title_id);

    -- 4번 규칙은 한국어 현지화가 없는 작품을 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ004', CONCAT('title:', ct.title_id)
      FROM content_title ct
     WHERE ct.status <> 'DELETED'
       AND NOT EXISTS (SELECT 1 FROM content_localization l WHERE l.title_id = ct.title_id AND l.lang_code = 'ko');

    -- 5번 규칙은 시즌이 없는 시리즈를 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ005', CONCAT('title:', ct.title_id)
      FROM content_title ct
     WHERE ct.title_type = 'SERIES' AND ct.status <> 'DELETED'
       AND NOT EXISTS (SELECT 1 FROM content_season s WHERE s.title_id = ct.title_id);

    -- 6번 규칙은 회차 번호가 1부터 시작하지 않거나 중간에 빠진 시즌을 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ006', CONCAT('season:', e.season_id)
      FROM content_episode e
     GROUP BY e.season_id
    HAVING MIN(e.episode_no) <> 1 OR MAX(e.episode_no) <> COUNT(*);

    -- 7번 규칙은 이름만 있는 인물을 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ007', CONCAT('person:', p.person_id)
      FROM content_person p
     WHERE p.name_only = 1;

    -- 8번 규칙은 출연진이 없는 영화를 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ008', CONCAT('title:', ct.title_id)
      FROM content_title ct
     WHERE ct.title_type = 'MOVIE' AND ct.status <> 'DELETED'
       AND NOT EXISTS (SELECT 1 FROM content_credit c WHERE c.title_id = ct.title_id);

    -- 9번 규칙은 10분이 지나도록 반영되지 않은 레거시 변경을 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ009', CONCAT(l.source_table, ':', l.source_seq)
      FROM legacy_change_log l
     WHERE l.applied_run_id IS NULL
       AND l.changed_at < CURRENT_TIMESTAMP(3) - INTERVAL 10 MINUTE;

    -- 10번 규칙은 시즌에 적힌 회차 수보다 들어간 회차가 적은 시즌을 찾는다
    INSERT INTO tmp_dq_violation
    SELECT 'DQ010', CONCAT('season:', s.season_id)
      FROM content_season s
      JOIN content_title ct ON ct.title_id = s.title_id AND ct.status <> 'DELETED'
     WHERE s.episode_count IS NOT NULL
       AND s.episode_count > (SELECT COUNT(*) FROM content_episode e WHERE e.season_id = s.season_id);

    -- 규칙마다 결과를 남기고 위반이 없는 규칙도 통과로 남긴다
    DELETE FROM dq_result WHERE job_run_id = p_job_run_id;
    INSERT INTO dq_result (job_run_id, rule_code, violation_count, threshold, result, sample_keys)
    SELECT p_job_run_id, r.rule_code, COALESCE(v.cnt, 0), r.threshold,
           IF(COALESCE(v.cnt, 0) > r.threshold, 'FAIL', 'PASS'), v.samples
      FROM dq_rule r
      LEFT JOIN (SELECT rule_code, COUNT(*) AS cnt,
                        GROUP_CONCAT(IF(rn <= 10, item_key, NULL) ORDER BY item_key SEPARATOR ', ') AS samples
                   FROM (SELECT rule_code, item_key,
                                ROW_NUMBER() OVER (PARTITION BY rule_code ORDER BY item_key) AS rn
                           FROM tmp_dq_violation) ranked
                  GROUP BY rule_code) v ON v.rule_code = r.rule_code
     WHERE r.enabled = 1;

    SELECT COUNT(*) INTO o_failed_rules FROM dq_result WHERE job_run_id = p_job_run_id AND result = 'FAIL';
    DROP TEMPORARY TABLE IF EXISTS tmp_dq_violation;
END$$

DELIMITER ;
