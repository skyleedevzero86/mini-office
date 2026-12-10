-- =====================================================================================
-- Flyway 마이그레이션: TMDB 인물 사진
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V16
-- 작성일: 2026-12-11
-- 설명: TMDB 인물 사진 경로를 인물 표에 담고 TMDB 출연진 저장 때 함께 넣는다.
--       예전 자료로 만든 인물은 사진이 없으므로 빈 값으로 둔다.
--       새로 받은 사진이 비어 있으면 이미 있던 사진을 지우지 않는다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

-- =====================================================================================
-- 1. 인물 사진 경로
-- 설명: TMDB가 알려 준 인물 사진의 경로를 담는다. 화면은 TMDB 그림 주소 앞부분을 붙여 쓴다
-- =====================================================================================
ALTER TABLE content_person
    ADD COLUMN profile_path VARCHAR(200) NULL COMMENT 'TMDB 인물 사진 경로' AFTER original_name;

DROP PROCEDURE IF EXISTS sp_title_tmdb_credit_apply;

DELIMITER $$

-- =====================================================================================
-- 2. TMDB 출연진 저장
-- 설명: 받은 목록으로 작품의 TMDB 출연진을 통째로 바꾼다. 여러 번 돌려도 결과가 같다.
--       사람은 TMDB 인물 번호로 찾고 없으면 새로 만들며 이름과 사진이 바뀌었으면 고친다.
--       예전 자료의 출연진과 예전 인물은 건드리지 않는다.
--       목록 한 줄은 id, name, originalName, profilePath, role, department, job, character, episodes, order 를 담는다
-- =====================================================================================
CREATE PROCEDURE sp_title_tmdb_credit_apply(
    IN    in_worker   VARCHAR(100),                                   -- 작업자
    IN    in_workip   VARCHAR(50),                                    -- 작업 IP
    IN    in_title_id BIGINT,                                         -- 작품 번호
    IN    in_credits  JSON,                                           -- TMDB 출연진 목록
    OUT   out_count   INT,                                            -- 반환: 저장한 줄 수
    INOUT rtn_cod     VARCHAR(1),                                     -- 반환: 1 성공, 0 실패
    INOUT err_msg     VARCHAR(1000)                                   -- 반환: 실패 사유
)
proc: BEGIN
    DECLARE v_total INT DEFAULT 0;
    DECLARE v_bad   INT DEFAULT 0;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1 err_msg = MESSAGE_TEXT;
        SET rtn_cod = '0', err_msg = LEFT(CONCAT('DB 오류: ', err_msg), 1000);
    END;

    SET rtn_cod = '0', err_msg = '', out_count = 0;

    IF NOT EXISTS (SELECT 1 FROM content_title WHERE title_id = in_title_id AND status <> 'DELETED') THEN
        SET err_msg = CONCAT('작품이 없거나 삭제되었습니다. 작품 번호 ', COALESCE(in_title_id, '-')); LEAVE proc;
    END IF;
    IF in_credits IS NULL OR JSON_TYPE(in_credits) <> 'ARRAY' THEN
        SET err_msg = '출연진 목록이 비어 있거나 목록 모양이 아닙니다.'; LEAVE proc;
    END IF;

    SET v_total = JSON_LENGTH(in_credits);
    IF v_total > 500 THEN
        SET err_msg = CONCAT('출연진은 한 번에 500줄까지 저장합니다. 받은 줄 ', v_total); LEAVE proc;
    END IF;

    SELECT COUNT(*) INTO v_bad
      FROM JSON_TABLE(in_credits, '$[*]' COLUMNS (
               pid  BIGINT       PATH '$.id',
               nm   VARCHAR(200) PATH '$.name',
               role VARCHAR(20)  PATH '$.role'
           )) jt
     WHERE jt.pid IS NULL OR jt.pid <= 0 OR NULLIF(TRIM(jt.nm), '') IS NULL
        OR jt.role IS NULL OR jt.role NOT IN ('CAST', 'DIRECTOR', 'WRITER', 'CREATOR', 'CREW');
    IF v_bad > 0 THEN
        SET err_msg = CONCAT('인물 번호, 이름, 맡은 일이 비었거나 맞지 않는 줄이 ', v_bad, '줄 있습니다.'); LEAVE proc;
    END IF;

    -- 1. 인물 만들기와 이름과 사진 고치기
    INSERT INTO content_person (person_name, original_name, profile_path, name_only, origin_system, origin_key)
    SELECT src.person_name, src.original_name, src.profile_path, 0, 'TMDB', src.origin_key
      FROM (
            SELECT CAST(jt.pid AS CHAR)          AS origin_key,
                   ANY_VALUE(TRIM(jt.nm))         AS person_name,
                   ANY_VALUE(NULLIF(TRIM(jt.onm), '')) AS original_name,
                   MAX(NULLIF(TRIM(jt.img), ''))  AS profile_path
              FROM JSON_TABLE(in_credits, '$[*]' COLUMNS (
                       pid BIGINT       PATH '$.id',
                       nm  VARCHAR(200) PATH '$.name',
                       onm VARCHAR(200) PATH '$.originalName',
                       img VARCHAR(200) PATH '$.profilePath'
                   )) jt
             GROUP BY jt.pid
           ) src
    ON DUPLICATE KEY UPDATE person_name = src.person_name,
                            original_name = COALESCE(src.original_name, content_person.original_name),
                            profile_path = COALESCE(src.profile_path, content_person.profile_path);

    -- 2. 작품의 TMDB 출연진 바꾸기
    DELETE FROM content_tmdb_credit WHERE title_id = in_title_id;

    INSERT INTO content_tmdb_credit (title_id, person_id, role_type, department, job, character_name, episode_count, credit_order)
    SELECT in_title_id, p.person_id, jt.role,
           ANY_VALUE(COALESCE(TRIM(jt.dept), '')),
           COALESCE(TRIM(jt.job), ''),
           COALESCE(TRIM(jt.chr), ''),
           MAX(jt.eps),
           COALESCE(MIN(jt.ord), 9999)
      FROM JSON_TABLE(in_credits, '$[*]' COLUMNS (
               pid  BIGINT       PATH '$.id',
               role VARCHAR(20)  PATH '$.role',
               dept VARCHAR(100) PATH '$.department',
               job  VARCHAR(100) PATH '$.job',
               chr  VARCHAR(300) PATH '$.character',
               eps  INT          PATH '$.episodes',
               ord  INT          PATH '$.order'
           )) jt
      JOIN content_person p ON p.origin_system = 'TMDB' AND p.origin_key = CAST(jt.pid AS CHAR)
     GROUP BY p.person_id, jt.role, COALESCE(TRIM(jt.job), ''), COALESCE(TRIM(jt.chr), '');
    SET out_count = ROW_COUNT();

    CALL sp_write_work_log('sp_title_tmdb_credit_apply', 'U', 'content_tmdb_credit', CAST(in_title_id AS CHAR),
                           CONCAT('TMDB 출연진 ', out_count, '줄 저장'), in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
