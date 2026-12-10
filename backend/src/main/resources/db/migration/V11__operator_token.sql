-- =====================================================================================
-- Flyway 마이그레이션: 운영 토큰
-- 프로젝트: Content Meta Migration
-- 마이그레이션 버전: V11
-- 작성일: 2026-12-09
-- 설명: 관리자가 운영 화면용 토큰을 사람마다 발급하고, 쓰는지와 언제 끝나는지를 본다.
--       토큰 원문은 저장하지 않고 해시값과 끝 네 글자만 저장한다. 원문은 발급할 때 한 번만 보여 준다.
--       발급과 폐기는 sp_operator_token_cud 프로시저가 맡고 작업 로그를 남긴다.
--       커밋과 롤백은 호출한 서비스 트랜잭션이 맡는다
-- =====================================================================================

-- =====================================================================================
-- 1. 운영 토큰
-- 설명: 사람마다 발급한 운영 토큰과 사용 기록을 담는 테이블
-- =====================================================================================
CREATE TABLE operator_token (
    token_id       BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '운영 토큰 번호',
    token_hash     CHAR(64)      NOT NULL                                 COMMENT '토큰 원문의 SHA-256 해시값',
    token_hint     VARCHAR(8)    NOT NULL                                 COMMENT '토큰 끝 네 글자. 사람이 토큰을 알아보는 데 쓴다',
    holder_name    VARCHAR(50)   NOT NULL                                 COMMENT '토큰을 받는 사람',
    memo           VARCHAR(200)                                           COMMENT '발급 사유',
    issued_by      VARCHAR(100)  NOT NULL                                 COMMENT '발급한 관리자',
    issued_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3)    COMMENT '발급일시',
    expires_at     DATETIME(3)   NOT NULL                                 COMMENT '끝나는 일시',
    first_used_at  DATETIME(3)                                            COMMENT '처음 쓴 일시',
    last_used_at   DATETIME(3)                                            COMMENT '마지막으로 쓴 일시',
    use_count      INT           NOT NULL DEFAULT 0                       COMMENT '쓴 횟수. 1분 안에 여러 번 쓰면 한 번으로 센다',
    revoked_at     DATETIME(3)                                            COMMENT '폐기일시',
    revoked_by     VARCHAR(100)                                           COMMENT '폐기한 관리자',
    PRIMARY KEY (token_id),
    UNIQUE KEY ux_operator_token_hash (token_hash),
    KEY ix_operator_token_issued (issued_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='관리자가 발급한 운영 토큰';

DELIMITER $$

-- =====================================================================================
-- 2. 운영 토큰 발급과 폐기
-- 설명: C는 발급, D는 폐기다. 발급은 받는 사람과 쓸 수 있는 날수를 받아 새 번호를 돌려주고, 폐기는 아직 끝나지 않은 토큰만 끝낸다
-- =====================================================================================
CREATE PROCEDURE sp_operator_token_cud(
    IN    in_operation   CHAR(1),                                     -- 작업 구분 C 발급 D 폐기
    IN    in_worker      VARCHAR(100),                                -- 작업자
    IN    in_workip      VARCHAR(50),                                 -- 작업 IP
    IN    in_token_id    BIGINT,                                      -- 폐기할 토큰 번호
    IN    in_token_hash  CHAR(64),                                    -- 발급할 토큰의 해시값
    IN    in_token_hint  VARCHAR(8),                                  -- 발급할 토큰의 끝 네 글자
    IN    in_holder_name VARCHAR(50),                                 -- 받는 사람
    IN    in_memo        VARCHAR(200),                                -- 발급 사유
    IN    in_valid_days  INT,                                         -- 쓸 수 있는 날수
    INOUT out_token_id   BIGINT,                                      -- 반환: 발급한 토큰 번호
    INOUT rtn_cod        VARCHAR(1),                                  -- 반환: 1 성공, 0 실패
    INOUT err_msg        VARCHAR(1000)                                -- 반환: 실패 사유
)
proc: BEGIN
    DECLARE v_holder VARCHAR(50) DEFAULT TRIM(in_holder_name);

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        GET DIAGNOSTICS CONDITION 1 err_msg = MESSAGE_TEXT;
        SET rtn_cod = '0', err_msg = LEFT(CONCAT('DB 오류: ', err_msg), 1000);
    END;

    SET rtn_cod = '0', err_msg = '';

    IF in_operation = 'C' THEN
        -- 발급: 받는 사람, 해시값, 날수를 확인하고 새 토큰을 넣는다
        IF NULLIF(v_holder, '') IS NULL THEN SET err_msg = '받는 사람을 적어 주세요.'; LEAVE proc; END IF;
        IF in_token_hash IS NULL OR CHAR_LENGTH(in_token_hash) <> 64 THEN SET err_msg = '토큰 해시값이 올바르지 않습니다.'; LEAVE proc; END IF;
        IF in_valid_days IS NULL OR in_valid_days < 1 OR in_valid_days > 90 THEN SET err_msg = '쓸 수 있는 날수는 1일부터 90일까지입니다.'; LEAVE proc; END IF;
        INSERT INTO operator_token (token_hash, token_hint, holder_name, memo, issued_by, expires_at)
        VALUES (in_token_hash, in_token_hint, v_holder, NULLIF(TRIM(in_memo), ''), in_worker,
                DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL in_valid_days DAY));
        SET out_token_id = LAST_INSERT_ID();
        CALL sp_write_work_log('sp_operator_token_cud', in_operation, 'operator_token', CAST(out_token_id AS CHAR), CONCAT(v_holder, ' ', in_valid_days, '일'), in_worker, in_workip);
    ELSEIF in_operation = 'D' THEN
        -- 폐기: 이미 폐기했거나 끝난 토큰은 다시 폐기하지 않는다
        UPDATE operator_token
           SET revoked_at = CURRENT_TIMESTAMP(3), revoked_by = in_worker
         WHERE token_id = in_token_id
           AND revoked_at IS NULL
           AND expires_at > CURRENT_TIMESTAMP(3);
        IF ROW_COUNT() = 0 THEN SET err_msg = '폐기할 수 있는 토큰이 없습니다. 이미 폐기했거나 기간이 끝났습니다.'; LEAVE proc; END IF;
        SET out_token_id = in_token_id;
        CALL sp_write_work_log('sp_operator_token_cud', in_operation, 'operator_token', CAST(in_token_id AS CHAR), '폐기', in_worker, in_workip);
    ELSE
        SET err_msg = '작업 구분은 발급 C 또는 폐기 D 여야 합니다.'; LEAVE proc;
    END IF;

    SET rtn_cod = '1';
END$$

DELIMITER ;
