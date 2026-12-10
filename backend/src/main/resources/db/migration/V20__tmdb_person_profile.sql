-- =====================================================================================
-- Flyway 마이그레이션: TMDB 인물 소개와 출연작
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V20
-- 작성일: 2026-12-11
-- 설명: TMDB 인물의 소개, 생일, 세상을 떠난 날, 태어난 곳, 주로 하는 일을 인물에 저장한다.
--       TMDB가 알려 준 출연작과 제작 참여작 전체를 인물마다 저장한다.
--       IMDb 인물 번호는 외부 번호로 잇고 이미 다른 대상에 붙은 번호는 건너뛴다.
--       인물 이름과 원래 이름은 바꾸지 않는다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

-- =====================================================================================
-- 1. 인물 소개 칸
-- 설명: TMDB에서 받은 인물 소개와 날짜와 받은 때를 담는다
-- =====================================================================================
ALTER TABLE content_person
    ADD COLUMN biography         TEXT                                     COMMENT '인물 소개' AFTER profile_path,
    ADD COLUMN birthday          DATE                                     COMMENT '생일' AFTER biography,
    ADD COLUMN deathday          DATE                                     COMMENT '세상을 떠난 날' AFTER birthday,
    ADD COLUMN birth_place       VARCHAR(200)                             COMMENT '태어난 곳' AFTER deathday,
    ADD COLUMN known_for         VARCHAR(30)                              COMMENT '주로 하는 일' AFTER birth_place,
    ADD COLUMN profile_synced_at DATETIME(3)                              COMMENT 'TMDB 인물 정보를 받은 때' AFTER known_for;

-- =====================================================================================
-- 2. TMDB 인물 출연작
-- 설명: TMDB 인물 하나가 나오거나 만든 작품 하나를 한 줄로 담는다.
--       같은 작품에 출연과 제작으로 모두 참여했으면 줄을 나눈다.
--       상대 작품이 우리 작품에 없어도 남긴다
-- =====================================================================================
CREATE TABLE content_person_work (
    tmdb_person_id BIGINT        NOT NULL                                 COMMENT 'TMDB 인물 번호',
    role_type      VARCHAR(10)   NOT NULL                                 COMMENT '참여 CAST 출연 CREW 제작',
    media_kind     VARCHAR(10)   NOT NULL                                 COMMENT '작품 종류 MOVIE 영화 TV 시리즈',
    tmdb_id        BIGINT        NOT NULL                                 COMMENT '작품의 TMDB 번호',
    work_title     VARCHAR(300)  NOT NULL                                 COMMENT '작품 제목',
    original_title VARCHAR(300)                                           COMMENT '작품 원래 제목',
    release_date   VARCHAR(10)                                            COMMENT '공개일',
    note           VARCHAR(500)                                           COMMENT '배역 이름이나 맡은 일',
    created_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)    COMMENT '만든 때',
    PRIMARY KEY (tmdb_person_id, role_type, media_kind, tmdb_id),
    CONSTRAINT ck_content_person_work_role CHECK (role_type IN ('CAST', 'CREW')),
    CONSTRAINT ck_content_person_work_kind CHECK (media_kind IN ('MOVIE', 'TV')),
    INDEX ix_content_person_work_target (media_kind, tmdb_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='TMDB 인물 출연작';

DELIMITER $$

-- =====================================================================================
-- 3. TMDB 인물 정보 저장
-- 설명: TMDB 인물 번호로 찾은 인물에 소개와 날짜를 넣고 출연작을 통째로 바꾼다.
--       인물은 TMDB에서 만든 인물과 검토에서 TMDB 인물 번호를 붙인 예전 인물을 모두 찾는다.
--       IMDb 인물 번호는 TMDB에서 만든 인물에만 잇는다.
--       목록 한 줄은 role, kind, id, title, originalTitle, date, note 를 담는다
-- =====================================================================================
CREATE PROCEDURE sp_person_tmdb_profile_apply(
    IN    in_worker         VARCHAR(100),                             -- 작업자
    IN    in_workip         VARCHAR(50),                              -- 작업 IP
    IN    in_tmdb_person_id BIGINT,                                   -- TMDB 인물 번호
    IN    in_biography      TEXT,                                     -- 인물 소개
    IN    in_birthday       VARCHAR(10),                              -- 생일
    IN    in_deathday       VARCHAR(10),                              -- 세상을 떠난 날
    IN    in_birth_place    VARCHAR(200),                             -- 태어난 곳
    IN    in_known_for      VARCHAR(30),                              -- 주로 하는 일
    IN    in_imdb_id        VARCHAR(20),                              -- IMDb 인물 번호
    IN    in_works          JSON,                                     -- 출연작 목록
    OUT   out_count         INT,                                      -- 반환: 저장한 출연작 줄 수
    OUT   out_note          VARCHAR(1000),                            -- 반환: 저장 내역
    INOUT rtn_cod           VARCHAR(1),                               -- 반환: 1 성공, 0 실패
    INOUT err_msg           VARCHAR(1000)                             -- 반환: 실패 사유
)
proc: BEGIN
    DECLARE v_key     VARCHAR(200) DEFAULT CAST(in_tmdb_person_id AS CHAR);
    DECLARE v_imdb    VARCHAR(20)  DEFAULT NULLIF(TRIM(in_imdb_id), '');
    DECLARE v_person  BIGINT;
    DECLARE v_found   INT DEFAULT 0;
    DECLARE v_total   INT DEFAULT 0;
    DECLARE v_bad     INT DEFAULT 0;
    DECLARE v_owner   VARCHAR(100);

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
               ttl VARCHAR(300) PATH '$.title'
           )) jt
     WHERE jt.rol IS NULL OR jt.rol NOT IN ('CAST', 'CREW')
        OR jt.knd IS NULL OR jt.knd NOT IN ('MOVIE', 'TV')
        OR jt.tid IS NULL OR jt.tid <= 0 OR NULLIF(TRIM(jt.ttl), '') IS NULL;
    IF v_bad > 0 THEN
        SET err_msg = CONCAT('참여, 종류, 번호, 제목이 비었거나 맞지 않는 줄이 ', v_bad, '줄 있습니다.'); LEAVE proc;
    END IF;

    -- 1. 인물 소개
    UPDATE content_person p
       SET p.biography = NULLIF(TRIM(in_biography), ''),
           p.birthday = STR_TO_DATE(NULLIF(TRIM(in_birthday), ''), '%Y-%m-%d'),
           p.deathday = STR_TO_DATE(NULLIF(TRIM(in_deathday), ''), '%Y-%m-%d'),
           p.birth_place = NULLIF(TRIM(in_birth_place), ''),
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
           ANY_VALUE(TRIM(jt.ttl)),
           ANY_VALUE(NULLIF(TRIM(jt.ottl), '')),
           ANY_VALUE(NULLIF(TRIM(jt.dt), '')),
           LEFT(ANY_VALUE(NULLIF(TRIM(jt.nt), '')), 500)
      FROM JSON_TABLE(in_works, '$[*]' COLUMNS (
               rol  VARCHAR(10)  PATH '$.role',
               knd  VARCHAR(10)  PATH '$.kind',
               tid  BIGINT       PATH '$.id',
               ttl  VARCHAR(300) PATH '$.title',
               ottl VARCHAR(300) PATH '$.originalTitle',
               dt   VARCHAR(10)  PATH '$.date',
               nt   VARCHAR(1000) PATH '$.note'
           )) jt
     GROUP BY jt.rol, jt.knd, jt.tid;
    SET out_count = ROW_COUNT();
    SET out_note = CONCAT(out_note, '출연작 ', out_count, '줄 저장; ');

    CALL sp_write_work_log('sp_person_tmdb_profile_apply', 'U', 'content_person', v_key, out_note, in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
