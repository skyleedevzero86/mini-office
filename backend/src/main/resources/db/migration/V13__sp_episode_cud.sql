-- =====================================================================================
-- Flyway 마이그레이션: 회차 넣기와 지우기
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V13
-- 작성일: 2026-12-09
-- 설명: TMDB와 견주어 빠진 회차를 운영자가 승인을 받아 넣고, 잘못 넣었으면 다시 지운다.
--       시즌이 아직 없으면 회차를 넣을 때 시즌도 함께 만든다.
--       레거시에서 온 원본 기준 값인 원제, 공개일, 상영 시간, 상태는 건드리지 않는다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

DELIMITER $$

-- =====================================================================================
-- 1. 회차 넣기와 지우기
-- 설명: C는 회차를 넣고, D는 회차를 지운다. C에서 시즌이 없으면 시즌을 먼저 만든다.
--       D에서 시즌 지우기를 켜면 회차가 하나도 남지 않은 시즌도 함께 지운다.
--       외부 ID가 붙은 회차와 시즌은 지우지 않는다
-- =====================================================================================
CREATE PROCEDURE sp_episode_cud(
    IN    in_operation      CHAR(1),                                  -- 작업 구분 C 넣기 D 지우기
    IN    in_worker         VARCHAR(100),                             -- 작업자
    IN    in_workip         VARCHAR(50),                              -- 작업 IP
    IN    in_title_id       BIGINT,                                   -- 작품 번호
    IN    in_season_no      SMALLINT,                                 -- 시즌 번호
    IN    in_episode_no     SMALLINT,                                 -- 회차 번호
    IN    in_episode_name   VARCHAR(300),                             -- 회차 제목
    IN    in_air_date       DATE,                                     -- 회차 방영일
    IN    in_runtime_min    SMALLINT,                                 -- 회차 길이 분
    IN    in_season_name    VARCHAR(300),                             -- 새로 만들 시즌 이름
    IN    in_season_air     DATE,                                     -- 새로 만들 시즌 첫 방영일
    IN    in_season_count   SMALLINT,                                 -- 새로 만들 시즌 회차 수
    IN    in_drop_season    TINYINT,                                  -- 1이면 빈 시즌도 지운다
    INOUT rtn_cod           VARCHAR(1),                               -- 반환: 1 성공, 0 실패
    INOUT err_msg           VARCHAR(1000)                             -- 반환: 실패 사유
)
proc: BEGIN
    DECLARE v_type       VARCHAR(10);
    DECLARE v_season_id  BIGINT;
    DECLARE v_episode_id BIGINT;
    DECLARE v_detail     VARCHAR(1000) DEFAULT '';
    DECLARE v_key        VARCHAR(200) DEFAULT CONCAT(in_title_id, ':', in_season_no, ':', in_episode_no);

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1 err_msg = MESSAGE_TEXT;
        SET rtn_cod = '0', err_msg = LEFT(CONCAT('DB 오류: ', err_msg), 1000);
    END;

    SET rtn_cod = '0', err_msg = '';

    -- 공통 입력값 확인
    SELECT title_type INTO v_type FROM content_title WHERE title_id = in_title_id AND status <> 'DELETED';
    IF v_type IS NULL THEN SET err_msg = CONCAT('작품 ', COALESCE(in_title_id, 0), '번이 없거나 삭제되었습니다.'); LEAVE proc; END IF;
    IF v_type <> 'SERIES' THEN SET err_msg = CONCAT('작품 ', in_title_id, '번은 시리즈가 아니라서 회차를 둘 수 없습니다.'); LEAVE proc; END IF;
    IF in_season_no IS NULL OR in_season_no < 0 OR in_season_no > 999 THEN SET err_msg = '시즌 번호는 0부터 999까지입니다.'; LEAVE proc; END IF;
    IF in_episode_no IS NULL OR in_episode_no < 1 OR in_episode_no > 9999 THEN SET err_msg = '회차 번호는 1부터 9999까지입니다.'; LEAVE proc; END IF;

    SELECT season_id INTO v_season_id FROM content_season WHERE title_id = in_title_id AND season_no = in_season_no;

    IF in_operation = 'C' THEN
        -- 넣기: 시즌이 없으면 만들고, 같은 번호 회차가 있으면 거절한다
        IF v_season_id IS NULL THEN
            INSERT INTO content_season (title_id, season_no, season_name, air_date, episode_count)
            VALUES (in_title_id, in_season_no, COALESCE(NULLIF(TRIM(in_season_name), ''), CONCAT('시즌 ', in_season_no)), in_season_air, in_season_count);
            SET v_season_id = LAST_INSERT_ID();
            SET v_detail = '시즌 새로 만듦 ';
        END IF;
        IF EXISTS (SELECT 1 FROM content_episode WHERE season_id = v_season_id AND episode_no = in_episode_no) THEN
            SET err_msg = CONCAT('시즌 ', in_season_no, '의 ', in_episode_no, '회는 이미 있습니다.'); LEAVE proc;
        END IF;
        IF in_runtime_min IS NOT NULL AND (in_runtime_min < 1 OR in_runtime_min > 999) THEN
            SET err_msg = '회차 길이는 1분부터 999분까지입니다.'; LEAVE proc;
        END IF;
        INSERT INTO content_episode (season_id, episode_no, episode_name, air_date, runtime_min)
        VALUES (v_season_id, in_episode_no, NULLIF(TRIM(in_episode_name), ''), in_air_date, in_runtime_min);
        SET v_detail = CONCAT(v_detail, '회차 넣음 ', COALESCE(NULLIF(TRIM(in_episode_name), ''), ''));
    ELSEIF in_operation = 'D' THEN
        -- 지우기: 외부 ID가 붙은 회차는 사람이 먼저 확인해야 하므로 지우지 않는다
        IF v_season_id IS NULL THEN SET err_msg = CONCAT('작품 ', in_title_id, '번에 시즌 ', in_season_no, '이 없습니다.'); LEAVE proc; END IF;
        SELECT episode_id INTO v_episode_id FROM content_episode WHERE season_id = v_season_id AND episode_no = in_episode_no;
        IF v_episode_id IS NULL THEN SET err_msg = CONCAT('시즌 ', in_season_no, '에 ', in_episode_no, '회가 없습니다.'); LEAVE proc; END IF;
        IF EXISTS (SELECT 1 FROM content_external_id WHERE entity_type = 'EPISODE' AND entity_id = v_episode_id) THEN
            SET err_msg = CONCAT(in_episode_no, '회에 외부 ID가 붙어 있어 지우지 않았습니다. 외부 ID를 먼저 끊어 주세요.'); LEAVE proc;
        END IF;
        DELETE FROM content_episode WHERE episode_id = v_episode_id;
        SET v_detail = '회차 지움';
        -- 빈 시즌 지우기: 요청했고, 회차와 외부 ID가 하나도 없을 때만 지운다
        IF in_drop_season = 1
           AND NOT EXISTS (SELECT 1 FROM content_episode WHERE season_id = v_season_id)
           AND NOT EXISTS (SELECT 1 FROM content_external_id WHERE entity_type = 'SEASON' AND entity_id = v_season_id) THEN
            DELETE FROM content_season WHERE season_id = v_season_id;
            SET v_detail = CONCAT(v_detail, ' 빈 시즌 지움');
        END IF;
    ELSE
        SET err_msg = '작업 구분은 넣기 C 또는 지우기 D 여야 합니다.'; LEAVE proc;
    END IF;

    UPDATE content_title SET meta_version = meta_version + 1 WHERE title_id = in_title_id;
    CALL sp_write_work_log('sp_episode_cud', in_operation, 'content_episode', v_key, LEFT(v_detail, 1000), in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
