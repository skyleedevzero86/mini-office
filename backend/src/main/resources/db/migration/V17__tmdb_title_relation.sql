-- =====================================================================================
-- Flyway 마이그레이션: TMDB 비슷한 작품과 추천 작품
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V17
-- 작성일: 2026-12-11
-- 설명: TMDB가 알려 준 비슷한 작품과 추천 작품을 작품마다 저장한다.
--       상대 작품이 우리 작품에 없어도 TMDB 번호와 제목과 포스터를 남겨 등록 후보로 쓴다.
--       영화와 시리즈는 TMDB 번호가 겹칠 수 있으므로 종류와 번호를 함께 쓴다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

-- =====================================================================================
-- 1. TMDB 작품 관계
-- 설명: 작품 하나와 TMDB가 비슷하다고 하거나 추천한 작품 하나를 한 줄로 담는다.
--       같은 작품이 비슷한 작품과 추천 작품에 모두 나오면 줄을 나눈다
-- =====================================================================================
CREATE TABLE content_tmdb_relation (
    title_id       BIGINT        NOT NULL                                 COMMENT '작품 번호',
    relation_type  VARCHAR(20)   NOT NULL                                 COMMENT '관계 SIMILAR 비슷한 작품 RECOMMENDATION 추천 작품',
    target_kind    VARCHAR(10)   NOT NULL                                 COMMENT '상대 작품 종류 MOVIE 영화 TV 시리즈',
    target_tmdb_id BIGINT        NOT NULL                                 COMMENT '상대 작품의 TMDB 번호',
    target_title   VARCHAR(300)  NOT NULL                                 COMMENT '상대 작품 제목',
    original_title VARCHAR(300)                                           COMMENT '상대 작품 원래 제목',
    poster_path    VARCHAR(200)                                           COMMENT '상대 작품 포스터 경로',
    release_date   VARCHAR(10)                                            COMMENT '상대 작품 공개일',
    vote_average   DECIMAL(4,2)                                           COMMENT 'TMDB 평점',
    rank_no        INT           NOT NULL                                 COMMENT 'TMDB가 알려 준 순서',
    created_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)    COMMENT '만든 때',
    PRIMARY KEY (title_id, relation_type, target_kind, target_tmdb_id),
    CONSTRAINT fk_content_tmdb_relation_title FOREIGN KEY (title_id) REFERENCES content_title (title_id),
    CONSTRAINT ck_content_tmdb_relation_type CHECK (relation_type IN ('SIMILAR', 'RECOMMENDATION')),
    CONSTRAINT ck_content_tmdb_relation_kind CHECK (target_kind IN ('MOVIE', 'TV')),
    INDEX ix_content_tmdb_relation_target (target_kind, target_tmdb_id),
    INDEX ix_content_tmdb_relation_rank (title_id, relation_type, rank_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='TMDB 비슷한 작품과 추천 작품';

DELIMITER $$

-- =====================================================================================
-- 2. TMDB 작품 관계 저장
-- 설명: 받은 목록으로 작품의 TMDB 관계를 통째로 바꾼다. 여러 번 돌려도 결과가 같다.
--       자기 자신을 가리키는 줄은 저장하지 않는다.
--       목록 한 줄은 type, kind, id, title, originalTitle, posterPath, date, vote, rank 를 담는다
-- =====================================================================================
CREATE PROCEDURE sp_title_tmdb_relation_apply(
    IN    in_worker    VARCHAR(100),                                  -- 작업자
    IN    in_workip    VARCHAR(50),                                   -- 작업 IP
    IN    in_title_id  BIGINT,                                        -- 작품 번호
    IN    in_relations JSON,                                          -- TMDB 관계 목록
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
    IF in_relations IS NULL OR JSON_TYPE(in_relations) <> 'ARRAY' THEN
        SET err_msg = '관계 목록이 비어 있거나 목록 모양이 아닙니다.'; LEAVE proc;
    END IF;

    SET v_total = JSON_LENGTH(in_relations);
    IF v_total > 200 THEN
        SET err_msg = CONCAT('관계는 한 번에 200줄까지 저장합니다. 받은 줄 ', v_total); LEAVE proc;
    END IF;

    SELECT COUNT(*) INTO v_bad
      FROM JSON_TABLE(in_relations, '$[*]' COLUMNS (
               typ  VARCHAR(20)  PATH '$.type',
               knd  VARCHAR(10)  PATH '$.kind',
               tid  BIGINT       PATH '$.id',
               ttl  VARCHAR(300) PATH '$.title'
           )) jt
     WHERE jt.typ IS NULL OR jt.typ NOT IN ('SIMILAR', 'RECOMMENDATION')
        OR jt.knd IS NULL OR jt.knd NOT IN ('MOVIE', 'TV')
        OR jt.tid IS NULL OR jt.tid <= 0 OR NULLIF(TRIM(jt.ttl), '') IS NULL;
    IF v_bad > 0 THEN
        SET err_msg = CONCAT('관계, 종류, 번호, 제목이 비었거나 맞지 않는 줄이 ', v_bad, '줄 있습니다.'); LEAVE proc;
    END IF;

    -- 1. 작품의 TMDB 관계 바꾸기
    DELETE FROM content_tmdb_relation WHERE title_id = in_title_id;

    INSERT INTO content_tmdb_relation (title_id, relation_type, target_kind, target_tmdb_id, target_title, original_title,
                                       poster_path, release_date, vote_average, rank_no)
    SELECT in_title_id, jt.typ, jt.knd, jt.tid,
           ANY_VALUE(TRIM(jt.ttl)),
           ANY_VALUE(NULLIF(TRIM(jt.ottl), '')),
           ANY_VALUE(NULLIF(TRIM(jt.img), '')),
           ANY_VALUE(NULLIF(TRIM(jt.dt), '')),
           ANY_VALUE(jt.vote),
           COALESCE(MIN(jt.rnk), 9999)
      FROM JSON_TABLE(in_relations, '$[*]' COLUMNS (
               typ  VARCHAR(20)  PATH '$.type',
               knd  VARCHAR(10)  PATH '$.kind',
               tid  BIGINT       PATH '$.id',
               ttl  VARCHAR(300) PATH '$.title',
               ottl VARCHAR(300) PATH '$.originalTitle',
               img  VARCHAR(200) PATH '$.posterPath',
               dt   VARCHAR(10)  PATH '$.date',
               vote DECIMAL(4,2) PATH '$.vote',
               rnk  INT          PATH '$.rank'
           )) jt
     WHERE NOT EXISTS (SELECT 1 FROM content_external_id e
                        WHERE e.entity_type = 'TITLE' AND e.entity_id = in_title_id
                          AND e.provider = IF(jt.knd = 'MOVIE', 'TMDB_MOVIE', 'TMDB_TV')
                          AND e.external_id = CAST(jt.tid AS CHAR))
     GROUP BY jt.typ, jt.knd, jt.tid;
    SET out_count = ROW_COUNT();

    CALL sp_write_work_log('sp_title_tmdb_relation_apply', 'U', 'content_tmdb_relation', CAST(in_title_id AS CHAR),
                           CONCAT('TMDB 관계 ', out_count, '줄 저장'), in_worker, in_workip);
    SET rtn_cod = '1';
END$$

DELIMITER ;
