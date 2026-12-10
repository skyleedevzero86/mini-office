-- =====================================================================================
-- Flyway 마이그레이션: 테이블
-- 프로젝트: AI Backoffice Platform
-- 마이그레이션 버전: V5
-- 작성일: 2026-12-02
-- 설명: 실행이 멈춘 승인과 만료 알림을 받지 못한 승인처럼 상태가 어긋난 기록을 하루 한 번 찾아 남긴다.
--       여러 서버가 떠 있어도 하루 한 번만 돌도록 예약 작업 잠금을 둔다
-- =====================================================================================

-- =====================================================================================
-- 1. 상태 어긋남 기록
-- 설명: 같은 점검에서 같은 대상이 다시 나오면 새로 쌓지 않고 마지막 발견 일시와 횟수만 올린다.
--       이슈는 처음 발견했을 때 한 번만 만들고 그 번호를 남긴다. 업무 데이터는 고치지 않는다
-- =====================================================================================
CREATE TABLE consistency_findings (
    id              BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '발견 기록 번호',
    check_code      VARCHAR(40)   NOT NULL                                 COMMENT '점검 종류',
    target_key      VARCHAR(100)  NOT NULL                                 COMMENT '어긋난 대상. 승인 요청 번호',
    issue_id        BIGINT                                                 COMMENT '만든 이슈 번호. 비어 있으면 아직 이슈를 만들지 못했다',
    first_found_at  DATETIME(6)   NOT NULL                                 COMMENT '처음 발견한 일시',
    last_found_at   DATETIME(6)   NOT NULL                                 COMMENT '마지막으로 발견한 일시',
    found_count     INT           NOT NULL DEFAULT 1                       COMMENT '발견한 횟수',
    PRIMARY KEY (id),
    UNIQUE KEY uk_consistency_findings_target (check_code, target_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상태 어긋남 기록';

-- =====================================================================================
-- 2. 예약 작업 잠금
-- 설명: 같은 시각에 여러 서버가 예약 작업을 시작해도 한 서버만 잠금을 얻어 실행한다.
--       오늘 이미 끝낸 작업은 다시 돌지 않는다
-- =====================================================================================
CREATE TABLE scheduler_locks (
    name            VARCHAR(60)   NOT NULL                                 COMMENT '예약 작업 이름',
    locked_until    DATETIME(6)                                            COMMENT '이 시각까지 잠겨 있다. 비어 있으면 잠겨 있지 않다',
    locked_by       VARCHAR(100)                                           COMMENT '잠금을 얻은 서버',
    last_run_date   DATE                                                   COMMENT '마지막으로 끝까지 실행한 날짜. 서울 날짜',
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='예약 작업 잠금';
