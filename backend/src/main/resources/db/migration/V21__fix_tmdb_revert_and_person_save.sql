-- =====================================================================================
-- Flyway 마이그레이션: TMDB 반영 되돌리기와 인물 정보 저장 보강
-- 프로젝트: Content Meta Migration
-- 작성일: 2026-12-11
-- 설명: TMDB 반영 되돌리기는 운영자가 고친 영어 현지화를 어떤 경우에도 덮지 않는다
--       되돌리기는 반영하기 전에 포스터와 IMDb 연결과 영어 현지화가 있었는지 모두 받아야 하고 하나라도 빠지면 거절한다
--       인물 정보 저장은 긴 제목과 긴 태어난 곳을 잘라 넣고 없는 날짜는 비워 둔다
--       저장 확정과 취소는 부른 서비스가 한 묶음으로 맡는다
-- =====================================================================================

DROP PROCEDURE IF EXISTS sp_title_tmdb_apply_revert;
DROP PROCEDURE IF EXISTS sp_person_tmdb_profile_apply;

DELIMITER $$

-- =====================================================================================
-- 1. TMDB 반영 되돌리기
-- 설명: 포스터는 반영하기 전에 있었으면 그 경로로 되돌리고 없었으면 비운다
--       반영하기 전에 IMDb 연결이 없었으면 TMDB 반영이 만든 연결만 뗀다
--       지금 영어 현지화가 운영자 값이면 건드리지 않고 아니면 반영하기 전 값으로 되돌린다
-- =====================================================================================
CREATE PROCEDURE sp_title_tmdb_apply_revert(
    IN    in_worker      VARCHAR(100),                                -- 작업자
    IN    in_workip      VARCHAR(50),                                 -- 접속 주소
    IN    in_title_id    BIGINT,                                      -- 작품 번호
    IN    in_had_poster  TINYINT,                                     -- 반영하기 전에 포스터가 있었으면 1
    IN    in_poster_path VARCHAR(300),                                -- 반영하기 전 포스터 경로
    IN    in_had_imdb    TINYINT,                                     -- 반영하기 전에 IMDb 연결이 있었으면 1
    IN    in_had_en      TINYINT,                                     -- 반영하기 전에 영어 현지화가 있었으면 1
    IN    in_en_title    VARCHAR(300),                                -- 반영하기 전 영어 제목
    IN    in_en_overview TEXT,                                        -- 반영하기 전 영어 줄거리
    IN    in_en_source   VARCHAR(20),                                 -- 반영하기 전 영어 현지화 출처
    OUT   out_note       VARCHAR(1000),                               -- 돌려줌 되돌린 내역
    INOUT rtn_cod        VARCHAR(1),                                  -- 돌려줌 성공 1 실패 0
    INOUT err_msg        VARCHAR(1000)                                -- 돌려줌 실패 까닭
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
    IF in_had_poster IS NULL OR in_had_imdb IS NULL OR in_had_en IS NULL THEN
        SET err_msg = '반영하기 전에 포스터, IMDb 연결, 영어 현지화가 있었는지 모두 알려 주어야 합니다.'; LEAVE proc;
    END IF;
    IF in_had_poster = 1 AND v_poster IS NULL THEN
        SET err_msg = '반영하기 전에 포스터가 있었다면 그 포스터 경로를 넣어야 합니다.'; LEAVE proc;
    END IF;
    IF v_poster IS NOT NULL AND v_poster NOT REGEXP '^/[A-Za-z0-9_.-]+$' THEN
        SET err_msg = CONCAT('포스터 경로 형식이 맞지 않습니다. 받은 값 ', v_poster); LEAVE proc;
    END IF;
    IF in_had_en = 1 AND (NULLIF(TRIM(in_en_title), '') IS NULL OR COALESCE(in_en_source, '') NOT IN ('LEGACY', 'TMDB', 'MT')) THEN
        SET err_msg = '되돌릴 영어 현지화의 제목이 비었거나 출처가 맞지 않습니다. 운영자 값은 반영이 바꾸지 않으므로 되돌리지 않습니다.'; LEAVE proc;
    END IF;

    -- 1. 포스터
    UPDATE content_title
       SET poster_path = v_poster, meta_version = meta_version + 1
     WHERE title_id = in_title_id AND NOT (poster_path <=> v_poster);
    SET out_note = CONCAT(out_note, IF(ROW_COUNT() > 0, '포스터 되돌림', '포스터 같음'), '; ');

    -- 2. IMDb 연결
    IF in_had_imdb = 0 THEN
        DELETE FROM content_external_id
         WHERE entity_type = 'TITLE' AND entity_id = in_title_id AND provider = 'IMDB' AND match_method = 'API';
        SET out_note = CONCAT(out_note, IF(ROW_COUNT() > 0, 'TMDB가 붙인 IMDb 연결 뗌', 'IMDb 연결 그대로'), '; ');
    END IF;

    -- 3. 영어 현지화
    SET v_source = (SELECT source FROM content_localization WHERE title_id = in_title_id AND lang_code = 'en');
    IF v_source = 'MANUAL' THEN
        SET out_note = CONCAT(out_note, '영어 현지화는 운영자 값이라 그대로 둠; ');
    ELSEIF in_had_en = 0 THEN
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

-- =====================================================================================
-- 2. TMDB 인물 정보 저장
-- 설명: TMDB 인물 번호로 찾은 인물에 소개와 날짜를 넣고 출연작을 지우고 받은 목록으로 다시 채운다
--       제목은 300자까지 넣고 태어난 곳은 200자까지 넣는다
--       달력에 없는 날짜는 비워 둔다
-- =====================================================================================
CREATE PROCEDURE sp_person_tmdb_profile_apply(
    IN    in_worker         VARCHAR(100),                             -- 작업자
    IN    in_workip         VARCHAR(50),                              -- 접속 주소
    IN    in_tmdb_person_id BIGINT,                                   -- TMDB 인물 번호
    IN    in_biography      TEXT,                                     -- 인물 소개
    IN    in_birthday       VARCHAR(10),                              -- 생일
    IN    in_deathday       VARCHAR(10),                              -- 세상을 떠난 날
    IN    in_birth_place    VARCHAR(1000),                             -- 태어난 곳
    IN    in_known_for      VARCHAR(30),                              -- 주로 하는 일
    IN    in_imdb_id        VARCHAR(20),                              -- IMDb 인물 번호
    IN    in_works          JSON,                                     -- 출연작 목록
    OUT   out_count         INT,                                      -- 돌려줌 저장한 출연작 줄 수
    OUT   out_note          VARCHAR(1000),                            -- 돌려줌 저장 내역
    INOUT rtn_cod           VARCHAR(1),                               -- 돌려줌 성공 1 실패 0
    INOUT err_msg           VARCHAR(1000)                             -- 돌려줌 실패 까닭
)
proc: BEGIN
    DECLARE v_key     VARCHAR(200) DEFAULT CAST(in_tmdb_person_id AS CHAR);
    DECLARE v_imdb    VARCHAR(20)  DEFAULT NULLIF(TRIM(in_imdb_id), '');
    DECLARE v_person  BIGINT;
    DECLARE v_found   INT DEFAULT 0;
    DECLARE v_total   INT DEFAULT 0;
    DECLARE v_bad     INT DEFAULT 0;
    DECLARE v_owner   VARCHAR(100);
    DECLARE v_birthday DATE;
    DECLARE v_deathday DATE;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1 err_msg = MESSAGE_TEXT;
        SET rtn_cod = '0', err_msg = LEFT(CONCAT('DB 오류: ', err_msg), 1000);
    END;

    SET rtn_cod = '0', err_msg = '', out_count = 0, out_note = '';

    IF in_tmdb_person_id IS NULL OR in_tmdb_person_id <= 0 THEN
        SET err_msg = 'TMDB 인물 번호가 비었거나 0 이하입니다.'; LEAVE proc;
    END IF;
    SET v_person = (SELECT person_id FROM content_person WHERE origin_system = 'TMDB' AND origin_key = v_key);
    SELECT COUNT(*) INTO v_found
      FROM content_person p
     WHERE (p.origin_system = 'TMDB' AND p.origin_key = v_key)
        OR EXISTS (SELECT 1 FROM content_external_id e
                    WHERE e.entity_type = 'PERSON' AND e.entity_id = p.person_id AND e.provider = 'TMDB_PERSON' AND e.external_id = v_key);
    IF v_found = 0 THEN
        SET err_msg = CONCAT('우리 자료에 없는 TMDB 인물입니다. TMDB 인물 번호 ', v_key); LEAVE proc;
    END IF;
    IF in_works IS NULL OR JSON_TYPE(in_works) <> 'ARRAY' THEN
        SET err_msg = '출연작 목록이 비어 있거나 목록 모양이 아닙니다.'; LEAVE proc;
    END IF;
    SET v_total = JSON_LENGTH(in_works);
    IF v_total > 1000 THEN
        SET err_msg = CONCAT('출연작은 한 번에 1000줄까지 저장합니다. 받은 줄 ', v_total); LEAVE proc;
    END IF;
    SELECT COUNT(*) INTO v_bad
      FROM JSON_TABLE(in_works, '$[*]' COLUMNS (
               rol VARCHAR(10)  PATH '$.role',
               knd VARCHAR(10)  PATH '$.kind',
               tid BIGINT       PATH '$.id',
               ttl VARCHAR(1000) PATH '$.title'
           )) jt
     WHERE jt.rol IS NULL OR jt.rol NOT IN ('CAST', 'CREW')
        OR jt.knd IS NULL OR jt.knd NOT IN ('MOVIE', 'TV')
        OR jt.tid IS NULL OR jt.tid <= 0 OR NULLIF(TRIM(jt.ttl), '') IS NULL;
    IF v_bad > 0 THEN
        SET err_msg = CONCAT('참여, 종류, 번호, 제목이 비었거나 맞지 않는 줄이 ', v_bad, '줄 있습니다.'); LEAVE proc;
    END IF;

    SET v_birthday = IF(NULLIF(TRIM(in_birthday), '') IS NOT NULL AND TRIM(in_birthday) REGEXP '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'
                        AND DATE_FORMAT(STR_TO_DATE(TRIM(in_birthday), '%Y-%m-%d'), '%Y-%m-%d') = TRIM(in_birthday),
                        STR_TO_DATE(TRIM(in_birthday), '%Y-%m-%d'), NULL);
    SET v_deathday = IF(NULLIF(TRIM(in_deathday), '') IS NOT NULL AND TRIM(in_deathday) REGEXP '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'
                        AND DATE_FORMAT(STR_TO_DATE(TRIM(in_deathday), '%Y-%m-%d'), '%Y-%m-%d') = TRIM(in_deathday),
                        STR_TO_DATE(TRIM(in_deathday), '%Y-%m-%d'), NULL);

    -- 1. 인물 소개
    UPDATE content_person p
       SET p.biography = NULLIF(TRIM(in_biography), ''),
           p.birthday = v_birthday,
           p.deathday = v_deathday,
           p.birth_place = LEFT(NULLIF(TRIM(in_birth_place), ''), 200),
           p.known_for = NULLIF(TRIM(in_known_for), ''),
           p.profile_synced_at = CURRENT_TIMESTAMP(3)
     WHERE (p.origin_system = 'TMDB' AND p.origin_key = v_key)
        OR EXISTS (SELECT 1 FROM content_external_id e
                    WHERE e.entity_type = 'PERSON' AND e.entity_id = p.person_id AND e.provider = 'TMDB_PERSON' AND e.external_id = v_key);
    SET out_note = CONCAT('인물 ', v_found, '명 소개 저장; ');

    -- 2. IMDb 인물 번호
    IF v_imdb IS NOT NULL AND v_person IS NOT NULL THEN
        IF NOT fn_external_id_format_ok('IMDB', 'PERSON', v_imdb) THEN
            SET out_note = CONCAT(out_note, 'IMDb 번호 형식이 맞지 않아 건너뜀; ');
        ELSEIF EXISTS (SELECT 1 FROM content_external_id WHERE entity_type = 'PERSON' AND entity_id = v_person AND provider = 'IMDB') THEN
            SET out_note = CONCAT(out_note, 'IMDb 번호 이미 연결됨; ');
        ELSE
            SET v_owner = (SELECT CONCAT(entity_type, ' ', entity_id) FROM content_external_id
                            WHERE provider = 'IMDB' AND external_id = v_imdb LIMIT 1);
            IF v_owner IS NOT NULL THEN
                SET out_note = CONCAT(out_note, 'IMDb 번호 ', v_imdb, '는 ', v_owner, '에 연결되어 있어 건너뜀; ');
            ELSE
                INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method, verified)
                VALUES ('PERSON', v_person, 'IMDB', v_imdb, 'API', 0);
                SET out_note = CONCAT(out_note, 'IMDb 번호 ', v_imdb, ' 연결; ');
            END IF;
        END IF;
    END IF;

    -- 3. 출연작 바꾸기
    DELETE FROM content_person_work WHERE tmdb_person_id = in_tmdb_person_id;

    INSERT INTO content_person_work (tmdb_person_id, role_type, media_kind, tmdb_id, work_title, original_title, release_date, note)
    SELECT in_tmdb_person_id, jt.rol, jt.knd, jt.tid,
           LEFT(ANY_VALUE(TRIM(jt.ttl)), 300),
           LEFT(ANY_VALUE(NULLIF(TRIM(jt.ottl), '')), 300),
           LEFT(ANY_VALUE(NULLIF(TRIM(jt.dt), '')), 10),
           LEFT(ANY_VALUE(NULLIF(TRIM(jt.nt), '')), 500)
      FROM JSON_TABLE(in_works, '$[*]' COLUMNS (
               rol  VARCHAR(10)  PATH '$.role',
               knd  VARCHAR(10)  PATH '$.kind',
               tid  BIGINT       PATH '$.id',
               ttl  VARCHAR(1000) PATH '$.title',
               ottl VARCHAR(1000) PATH '$.originalTitle',
               dt   VARCHAR(20)  PATH '$.date',
               nt   VARCHAR(1000) PATH '$.note'
           )) jt
     GROUP BY jt.rol, jt.knd, jt.tid;
    SET out_count = ROW_COUNT();
    SET out_note = CONCAT(out_note, '출연작 ', out_count, '줄 저장; ');

    CALL sp_write_work_log('sp_person_tmdb_profile_apply', 'U', 'content_person', v_key, out_note, in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
