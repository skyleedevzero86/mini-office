-- =====================================================================================
-- Flyway 마이그레이션: TMDB 반영 되돌리기
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V19
-- 작성일: 2026-12-11
-- 설명: TMDB 반영으로 바뀐 포스터, IMDb 연결, 영어 현지화를 반영하기 전 값으로 되돌린다.
--       반영하기 전 값은 부르는 쪽이 반영 직전에 남겨 둔 값을 받는다.
--       IMDb 연결은 TMDB 반영이 만든 연결만 떼고 운영자가 붙인 연결은 그대로 둔다.
--       되돌리는 사이 운영자가 고친 영어 현지화는 덮지 않는다.
--       원래 제목, 공개일, 상영 시간, 상태는 반영도 되돌리기도 건드리지 않는다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

DELIMITER $$

-- =====================================================================================
-- 1. TMDB 반영 되돌리기
-- 설명: 포스터는 받은 값으로 바꾸고 받은 값이 비면 포스터를 비운다.
--       반영하기 전에 IMDb 연결이 없었으면 TMDB 반영이 만든 연결을 뗀다.
--       반영하기 전에 영어 현지화가 없었으면 TMDB 출처 영어 현지화를 지우고 있었으면 그 값과 출처로 되돌린다
-- =====================================================================================
CREATE PROCEDURE sp_title_tmdb_apply_revert(
    IN    in_worker      VARCHAR(100),                                -- 작업자
    IN    in_workip      VARCHAR(50),                                 -- 작업 IP
    IN    in_title_id    BIGINT,                                      -- 작품 번호
    IN    in_poster_path VARCHAR(300),                                -- 반영하기 전 포스터 경로
    IN    in_had_imdb    TINYINT,                                     -- 반영하기 전에 IMDb 연결이 있었으면 1
    IN    in_had_en      TINYINT,                                     -- 반영하기 전에 영어 현지화가 있었으면 1
    IN    in_en_title    VARCHAR(300),                                -- 반영하기 전 영어 제목
    IN    in_en_overview TEXT,                                        -- 반영하기 전 영어 줄거리
    IN    in_en_source   VARCHAR(20),                                 -- 반영하기 전 영어 현지화 출처
    OUT   out_note       VARCHAR(1000),                               -- 반환: 되돌린 내역
    INOUT rtn_cod        VARCHAR(1),                                  -- 반환: 1 성공, 0 실패
    INOUT err_msg        VARCHAR(1000)                                -- 반환: 실패 사유
)
proc: BEGIN
    DECLARE v_poster VARCHAR(300) DEFAULT NULLIF(TRIM(in_poster_path), '');
    DECLARE v_source VARCHAR(20);

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1 err_msg = MESSAGE_TEXT;
        SET rtn_cod = '0', err_msg = LEFT(CONCAT('DB 오류: ', err_msg), 1000);
    END;

    SET rtn_cod = '0', err_msg = '', out_note = '';

    IF NOT EXISTS (SELECT 1 FROM content_title WHERE title_id = in_title_id AND status <> 'DELETED') THEN
        SET err_msg = CONCAT('작품이 없거나 삭제되었습니다. 작품 번호 ', COALESCE(in_title_id, '-')); LEAVE proc;
    END IF;
    IF v_poster IS NOT NULL AND v_poster NOT REGEXP '^/[A-Za-z0-9_.-]+$' THEN
        SET err_msg = CONCAT('포스터 경로 형식이 맞지 않습니다. 받은 값 ', v_poster); LEAVE proc;
    END IF;
    IF in_had_en = 1 AND (NULLIF(TRIM(in_en_title), '') IS NULL OR in_en_source NOT IN ('LEGACY', 'TMDB', 'MANUAL', 'MT')) THEN
        SET err_msg = '되돌릴 영어 현지화의 제목이 비었거나 출처가 맞지 않습니다.'; LEAVE proc;
    END IF;

    -- 1. 포스터
    UPDATE content_title
       SET poster_path = v_poster, meta_version = meta_version + 1
     WHERE title_id = in_title_id AND NOT (poster_path <=> v_poster);
    SET out_note = CONCAT(out_note, IF(ROW_COUNT() > 0, '포스터 되돌림', '포스터 같음'), '; ');

    -- 2. IMDb 연결
    IF COALESCE(in_had_imdb, 0) = 0 THEN
        DELETE FROM content_external_id
         WHERE entity_type = 'TITLE' AND entity_id = in_title_id AND provider = 'IMDB' AND match_method = 'API';
        SET out_note = CONCAT(out_note, IF(ROW_COUNT() > 0, 'TMDB가 붙인 IMDb 연결 뗌', 'IMDb 연결 그대로'), '; ');
    END IF;

    -- 3. 영어 현지화
    SET v_source = (SELECT source FROM content_localization WHERE title_id = in_title_id AND lang_code = 'en');
    IF v_source = 'MANUAL' AND NOT (COALESCE(in_had_en, 0) = 1 AND in_en_source = 'MANUAL') THEN
        SET out_note = CONCAT(out_note, '영어 현지화는 운영자 값이라 그대로 둠; ');
    ELSEIF COALESCE(in_had_en, 0) = 0 THEN
        DELETE FROM content_localization WHERE title_id = in_title_id AND lang_code = 'en' AND source = 'TMDB';
        SET out_note = CONCAT(out_note, IF(ROW_COUNT() > 0, '영어 현지화 지움', '영어 현지화 없음'), '; ');
    ELSE
        INSERT INTO content_localization (title_id, lang_code, local_title, overview, source)
        VALUES (in_title_id, 'en', TRIM(in_en_title), NULLIF(TRIM(in_en_overview), ''), in_en_source)
        ON DUPLICATE KEY UPDATE local_title = VALUES(local_title), overview = VALUES(overview), source = VALUES(source);
        SET out_note = CONCAT(out_note, '영어 현지화 되돌림; ');
    END IF;

    CALL sp_write_work_log('sp_title_tmdb_apply_revert', 'U', 'content_title', CAST(in_title_id AS CHAR), out_note, in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
