-- =====================================================================================
-- Flyway 마이그레이션: TMDB 회차별 출연진
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V22
-- 작성일: 2026-12-11
-- 설명: 시리즈의 회차마다 TMDB가 알려 준 고정 출연진과 특별 출연진을 담는다.
--       작품 단위 출연진만으로는 두 배우가 같은 회차에 함께 나왔는지 알 수 없어서 회차 단위로 따로 둔다.
--       회차 번호는 TMDB 시즌과 회차 번호를 그대로 쓰고 우리 회차 표와 잇지 않는다.
--       사람은 V15와 같이 TMDB 인물 번호로 찾고 없으면 새로 만든다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

-- =====================================================================================
-- 1. TMDB 회차별 출연진
-- 설명: 작품, 시즌, 회차, 사람, 출연 종류 하나에 한 줄이다.
--       출연 종류는 고정 출연 CAST 와 특별 출연 GUEST 두 가지다
-- =====================================================================================
CREATE TABLE content_tmdb_episode_credit (
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    season_no      INT          NOT NULL                                  COMMENT 'TMDB 시즌 번호',
    episode_no     INT          NOT NULL                                  COMMENT 'TMDB 회차 번호',
    person_id      BIGINT       NOT NULL                                  COMMENT '인물 번호',
    credit_kind    VARCHAR(10)  NOT NULL                                  COMMENT '출연 종류 CAST 고정 출연 GUEST 특별 출연',
    character_name VARCHAR(300) NOT NULL DEFAULT ''                       COMMENT '배역 이름',
    credit_order   INT          NOT NULL DEFAULT 9999                     COMMENT '보여 줄 순서',
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)     COMMENT '만든 때',
    PRIMARY KEY (title_id, season_no, episode_no, person_id, credit_kind),
    CONSTRAINT fk_content_tmdb_episode_credit_title FOREIGN KEY (title_id) REFERENCES content_title (title_id),
    CONSTRAINT fk_content_tmdb_episode_credit_person FOREIGN KEY (person_id) REFERENCES content_person (person_id),
    CONSTRAINT ck_content_tmdb_episode_credit_kind CHECK (credit_kind IN ('CAST', 'GUEST')),
    INDEX ix_content_tmdb_episode_credit_person (person_id, title_id, season_no, episode_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='TMDB 회차별 출연진';

DELIMITER $$

-- =====================================================================================
-- 2. TMDB 회차별 출연진 저장
-- 설명: 받은 목록으로 작품 한 시즌의 회차별 출연진을 통째로 바꾼다. 여러 번 돌려도 결과가 같다.
--       사람은 TMDB 인물 번호로 찾고 없으면 새로 만들며 이름이 바뀌었으면 이름을 고친다.
--       목록 한 줄은 episode, id, name, originalName, kind, character, order 를 담는다.
--       빈 목록이면 그 시즌의 회차별 출연진을 지우기만 한다
-- =====================================================================================
CREATE PROCEDURE sp_title_tmdb_episode_credit_apply(
    IN    in_worker    VARCHAR(100),                                  -- 작업자
    IN    in_workip    VARCHAR(50),                                   -- 작업 IP
    IN    in_title_id  BIGINT,                                        -- 작품 번호
    IN    in_season_no INT,                                           -- TMDB 시즌 번호
    IN    in_credits   JSON,                                          -- 회차별 출연진 목록
    OUT   out_count    INT,                                           -- 반환: 저장한 줄 수
    INOUT rtn_cod      VARCHAR(1),                                    -- 반환: 1 성공, 0 실패
    INOUT err_msg      VARCHAR(1000)                                  -- 반환: 실패 사유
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
    IF in_season_no IS NULL OR in_season_no < 0 THEN
        SET err_msg = '시즌 번호가 비었거나 0보다 작습니다.'; LEAVE proc;
    END IF;
    IF in_credits IS NULL OR JSON_TYPE(in_credits) <> 'ARRAY' THEN
        SET err_msg = '회차별 출연진 목록이 비어 있거나 목록 모양이 아닙니다.'; LEAVE proc;
    END IF;

    SET v_total = JSON_LENGTH(in_credits);
    IF v_total > 30000 THEN
        SET err_msg = CONCAT('회차별 출연진은 한 시즌에 30000줄까지 저장합니다. 받은 줄 ', v_total); LEAVE proc;
    END IF;

    SELECT COUNT(*) INTO v_bad
      FROM JSON_TABLE(in_credits, '$[*]' COLUMNS (
               ep   INT          PATH '$.episode',
               pid  BIGINT       PATH '$.id',
               nm   VARCHAR(200) PATH '$.name',
               knd  VARCHAR(10)  PATH '$.kind'
           )) jt
     WHERE jt.ep IS NULL OR jt.ep < 0 OR jt.pid IS NULL OR jt.pid <= 0 OR NULLIF(TRIM(jt.nm), '') IS NULL
        OR jt.knd IS NULL OR jt.knd NOT IN ('CAST', 'GUEST');
    IF v_bad > 0 THEN
        SET err_msg = CONCAT('회차, 인물 번호, 이름, 출연 종류가 비었거나 맞지 않는 줄이 ', v_bad, '줄 있습니다.'); LEAVE proc;
    END IF;

    -- 1. 인물 만들기와 이름 고치기
    INSERT INTO content_person (person_name, original_name, name_only, origin_system, origin_key)
    SELECT src.person_name, src.original_name, 0, 'TMDB', src.origin_key
      FROM (
            SELECT CAST(jt.pid AS CHAR)               AS origin_key,
                   LEFT(ANY_VALUE(TRIM(jt.nm)), 200)  AS person_name,
                   LEFT(ANY_VALUE(NULLIF(TRIM(jt.onm), '')), 200) AS original_name
              FROM JSON_TABLE(in_credits, '$[*]' COLUMNS (
                       pid BIGINT       PATH '$.id',
                       nm  VARCHAR(500) PATH '$.name',
                       onm VARCHAR(500) PATH '$.originalName'
                   )) jt
             GROUP BY jt.pid
           ) src
    ON DUPLICATE KEY UPDATE person_name = src.person_name,
                            original_name = COALESCE(src.original_name, content_person.original_name);

    -- 2. 시즌의 회차별 출연진 바꾸기
    DELETE FROM content_tmdb_episode_credit WHERE title_id = in_title_id AND season_no = in_season_no;

    INSERT INTO content_tmdb_episode_credit (title_id, season_no, episode_no, person_id, credit_kind, character_name, credit_order)
    SELECT in_title_id, in_season_no, jt.ep, p.person_id, jt.knd,
           LEFT(COALESCE(ANY_VALUE(TRIM(jt.chr)), ''), 300),
           COALESCE(MIN(jt.ord), 9999)
      FROM JSON_TABLE(in_credits, '$[*]' COLUMNS (
               ep   INT           PATH '$.episode',
               pid  BIGINT        PATH '$.id',
               knd  VARCHAR(10)   PATH '$.kind',
               chr  VARCHAR(1000) PATH '$.character',
               ord  INT           PATH '$.order'
           )) jt
      JOIN content_person p ON p.origin_system = 'TMDB' AND p.origin_key = CAST(jt.pid AS CHAR)
     GROUP BY jt.ep, p.person_id, jt.knd;
    SET out_count = ROW_COUNT();

    CALL sp_write_work_log('sp_title_tmdb_episode_credit_apply', 'U', 'content_tmdb_episode_credit', CONCAT(in_title_id, ':', in_season_no),
                           CONCAT('TMDB 회차별 출연진 ', out_count, '줄 저장'), in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
