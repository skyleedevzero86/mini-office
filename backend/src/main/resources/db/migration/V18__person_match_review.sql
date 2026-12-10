-- =====================================================================================
-- Flyway 마이그레이션: 인물 검토
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V18
-- 작성일: 2026-12-11
-- 설명: 예전 자료에서 이름만으로 만든 인물과 같은 이름의 TMDB 인물을 사람이 보고 같은 사람인지 정한 결과를 남긴다.
--       같은 사람이면 예전 인물에 TMDB 인물 번호를 붙이고 이름만 있는 인물 표시를 끈다.
--       다른 사람이면 결과만 남겨 다시 검토 목록에 나오지 않게 한다.
--       같은 사람으로 정했던 것을 다른 사람으로 바꾸면 붙였던 TMDB 인물 번호를 뗀다.
--       같은 TMDB 인물 번호를 두 인물에 붙이지 않는다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

-- =====================================================================================
-- 1. 인물 검토 결과
-- 설명: 예전 인물 하나와 TMDB 인물 하나를 두고 사람이 정한 결과를 한 줄로 담는다
-- =====================================================================================
CREATE TABLE content_person_match (
    legacy_person_id BIGINT       NOT NULL                                COMMENT '예전 자료 인물 번호',
    tmdb_person_id   BIGINT       NOT NULL                                COMMENT 'TMDB 인물 번호가 아닌 우리 인물 번호',
    decision         VARCHAR(10)  NOT NULL                                COMMENT '결과 SAME 같은 사람 DIFFERENT 다른 사람',
    decided_by       VARCHAR(100) NOT NULL                                COMMENT '정한 사람',
    decided_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '정한 때',
    PRIMARY KEY (legacy_person_id, tmdb_person_id),
    CONSTRAINT fk_content_person_match_legacy FOREIGN KEY (legacy_person_id) REFERENCES content_person (person_id),
    CONSTRAINT fk_content_person_match_tmdb FOREIGN KEY (tmdb_person_id) REFERENCES content_person (person_id),
    CONSTRAINT ck_content_person_match_decision CHECK (decision IN ('SAME', 'DIFFERENT')),
    INDEX ix_content_person_match_tmdb (tmdb_person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='인물 검토 결과';

DELIMITER $$

-- =====================================================================================
-- 2. 인물 검토 저장
-- 설명: 예전 인물과 TMDB 인물이 같은 사람인지 다른 사람인지 저장한다.
--       같은 사람이면 예전 인물에 TMDB 인물 번호를 붙인다.
--       그 번호가 이미 다른 인물에 붙었거나 예전 인물에 다른 TMDB 번호가 붙었으면 거절한다.
--       다른 사람이면 결과만 남기고 이 둘을 이어 두었던 번호가 있으면 뗀다
-- =====================================================================================
CREATE PROCEDURE sp_person_match_review(
    IN    in_worker           VARCHAR(100),                           -- 작업자
    IN    in_workip           VARCHAR(50),                            -- 작업 IP
    IN    in_legacy_person_id BIGINT,                                 -- 예전 자료 인물 번호
    IN    in_tmdb_person_id   BIGINT,                                 -- TMDB에서 받은 우리 인물 번호
    IN    in_decision         VARCHAR(10),                            -- SAME 또는 DIFFERENT
    INOUT rtn_cod             VARCHAR(1),                             -- 반환: 1 성공, 0 실패
    INOUT err_msg             VARCHAR(1000)                           -- 반환: 실패 사유
)
proc: BEGIN
    DECLARE v_tmdb_key   VARCHAR(200);
    DECLARE v_owner      BIGINT;
    DECLARE v_linked     VARCHAR(50);
    DECLARE v_key        VARCHAR(200) DEFAULT CONCAT(in_legacy_person_id, ':', in_tmdb_person_id);

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1 err_msg = MESSAGE_TEXT;
        SET rtn_cod = '0', err_msg = LEFT(CONCAT('DB 오류: ', err_msg), 1000);
    END;

    SET rtn_cod = '0', err_msg = '';

    IF in_decision IS NULL OR in_decision NOT IN ('SAME', 'DIFFERENT') THEN
        SET err_msg = '결과는 SAME 또는 DIFFERENT 여야 합니다.'; LEAVE proc;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM content_person WHERE person_id = in_legacy_person_id AND origin_system = 'LEGACY_NAME') THEN
        SET err_msg = CONCAT('예전 자료 인물이 아닙니다. 인물 번호 ', COALESCE(in_legacy_person_id, '-')); LEAVE proc;
    END IF;
    SELECT origin_key INTO v_tmdb_key
      FROM content_person WHERE person_id = in_tmdb_person_id AND origin_system = 'TMDB';
    IF v_tmdb_key IS NULL THEN
        SET err_msg = CONCAT('TMDB 인물이 아닙니다. 인물 번호 ', COALESCE(in_tmdb_person_id, '-')); LEAVE proc;
    END IF;

    SELECT external_id INTO v_linked
      FROM content_external_id
     WHERE entity_type = 'PERSON' AND entity_id = in_legacy_person_id AND provider = 'TMDB_PERSON';

    IF in_decision = 'SAME' THEN
        -- 1. 번호 충돌 확인
        IF v_linked IS NOT NULL AND v_linked <> v_tmdb_key THEN
            SET err_msg = CONCAT('이 인물에는 이미 TMDB 인물 번호 ', v_linked, '가 붙어 있습니다. 먼저 그 결과를 다른 사람으로 바꾸세요.'); LEAVE proc;
        END IF;
        SELECT entity_id INTO v_owner
          FROM content_external_id
         WHERE provider = 'TMDB_PERSON' AND external_id = v_tmdb_key AND entity_id <> in_legacy_person_id
         LIMIT 1;
        IF v_owner IS NOT NULL THEN
            SET err_msg = CONCAT('TMDB 인물 번호 ', v_tmdb_key, '는 이미 인물 ', v_owner, '에 붙어 있습니다.'); LEAVE proc;
        END IF;

        -- 2. 예전 인물에 TMDB 인물 번호 붙이기
        IF v_linked IS NULL THEN
            INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method, verified)
            VALUES ('PERSON', in_legacy_person_id, 'TMDB_PERSON', v_tmdb_key, 'MANUAL', 1);
        END IF;
    ELSEIF v_linked = v_tmdb_key THEN
        -- 3. 같은 사람으로 정했던 것을 되돌리기
        DELETE FROM content_external_id
         WHERE entity_type = 'PERSON' AND entity_id = in_legacy_person_id AND provider = 'TMDB_PERSON';
    END IF;

    UPDATE content_person
       SET name_only = IF(EXISTS (SELECT 1 FROM content_external_id e WHERE e.entity_type = 'PERSON' AND e.entity_id = in_legacy_person_id), 0, 1)
     WHERE person_id = in_legacy_person_id;

    -- 4. 결과 남기기
    INSERT INTO content_person_match (legacy_person_id, tmdb_person_id, decision, decided_by)
    VALUES (in_legacy_person_id, in_tmdb_person_id, in_decision, COALESCE(NULLIF(TRIM(in_worker), ''), '관리자'))
    ON DUPLICATE KEY UPDATE decision = VALUES(decision), decided_by = VALUES(decided_by);

    CALL sp_write_work_log('sp_person_match_review', 'U', 'content_person_match', v_key,
                           CONCAT('인물 검토 ', in_decision), in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
