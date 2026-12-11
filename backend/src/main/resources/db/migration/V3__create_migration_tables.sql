-- =====================================================================================
-- Flyway 마이그레이션: 구시스템에서 새 구조로 옮기는 이관 관리 테이블
-- 프로젝트: Content Meta Migration
-- 작성일: 2026-11-22
-- 설명: 이관 작업과 검증 결과와 처리 대상 키와 구시스템 변경 기록과 대조 결과 테이블을 만든다
--       서비스를 멈추지 않고 옮기려고 테이블 추가와 기존 행 옮기기와 변경분 따라잡기와 대조와 읽기 전환과 정리 순서로 간다
--       기존 행은 묶음 단위로 옮기고 변경분은 구시스템 테이블에 걸린 자동 기록으로 따라잡는다
-- =====================================================================================

-- =====================================================================================
-- 1. 이관 작업
-- 설명: 기존 행 옮기기와 변경분 따라잡기 작업의 상태와 진행 위치와 처리 건수를 남긴다
-- =====================================================================================
CREATE TABLE migration_run (
    run_id            BIGINT       NOT NULL AUTO_INCREMENT                COMMENT '이관 작업 번호',
    mode              VARCHAR(10)  NOT NULL                               COMMENT '기존 행 옮기기와 변경분 따라잡기와 대조 가운데 하나인 작업 방식',
    status            VARCHAR(30)  NOT NULL DEFAULT 'CREATED'             COMMENT '대기와 실행 중과 완료와 검증 오류 있는 완료와 실패 가운데 하나인 작업 상태',
    description       VARCHAR(200)                                        COMMENT '작업 설명',
    batch_size        INT          NOT NULL DEFAULT 500                   COMMENT '묶음 하나의 최대 원본 행 수',
    last_movie_seq    INT          NOT NULL DEFAULT 0                     COMMENT '마지막으로 처리한 영화 순번',
    last_tv_seq       INT          NOT NULL DEFAULT 0                     COMMENT '마지막으로 처리한 방송 시리즈 순번',
    last_cartoon_seq  INT          NOT NULL DEFAULT 0                     COMMENT '마지막으로 처리한 애니메이션 순번',
    batch_count       INT          NOT NULL DEFAULT 0                     COMMENT '처리한 묶음 수',
    attempt_count     INT          NOT NULL DEFAULT 0                     COMMENT '다시 돌린 횟수를 합친 실행 횟수',
    error_count       INT          NOT NULL DEFAULT 0                     COMMENT '누적 검증 오류 건수',
    info_count        INT          NOT NULL DEFAULT 0                     COMMENT '누적 검증 안내 건수',
    upserted_titles   INT          NOT NULL DEFAULT 0                     COMMENT '누적 반영한 작품 수',
    upserted_credits  INT          NOT NULL DEFAULT 0                     COMMENT '누적 반영한 출연 수',
    upserted_episodes INT          NOT NULL DEFAULT 0                     COMMENT '누적 반영한 에피소드 수',
    error_message     TEXT                                                COMMENT '마지막 실패 까닭',
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '작업 만든 때',
    started_at        DATETIME(3)                                         COMMENT '마지막 실행 시작 때',
    finished_at       DATETIME(3)                                         COMMENT '마지막 실행 끝난 때',
    PRIMARY KEY (run_id),
    CONSTRAINT ck_migration_run_mode CHECK (mode IN ('BACKFILL', 'SYNC', 'VERIFY')),
    CONSTRAINT ck_migration_run_status CHECK (status IN ('CREATED', 'RUNNING', 'COMPLETED', 'COMPLETED_WITH_ISSUES', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='구시스템에서 새 구조로 옮기는 이관 작업';

-- =====================================================================================
-- 2. 이관 검증 결과
-- 설명: 오류 행은 옮기지 않고 안내 행은 옮기면서 안내만 남긴다
-- =====================================================================================
CREATE TABLE migration_issue (
    issue_id          BIGINT       NOT NULL AUTO_INCREMENT                COMMENT '검증 결과 번호',
    run_id            BIGINT       NOT NULL                               COMMENT '이관 작업 번호',
    source_table      VARCHAR(30)  NOT NULL                               COMMENT '영화와 방송 시리즈와 애니메이션 가운데 하나인 원본 테이블',
    source_key        VARCHAR(100) NOT NULL                               COMMENT '구시스템 순번',
    issue_type        VARCHAR(40)  NOT NULL                               COMMENT '필수 값 없음과 형식 오류와 중복과 코드 대응 실패와 외부 번호 없음과 이름만 있는 인물과 화수 범위 오류 같은 검증 종류',
    severity          VARCHAR(5)   NOT NULL                               COMMENT '옮기지 않는 오류 또는 옮기고 알리는 안내',
    message           VARCHAR(500) NOT NULL                               COMMENT '한국어 까닭',
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '남긴 때',
    PRIMARY KEY (issue_id),
    CONSTRAINT ck_migration_issue_severity CHECK (severity IN ('ERROR', 'INFO')),
    KEY ix_migration_issue_row (run_id, source_table, source_key, severity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='이관 검증 결과';

-- =====================================================================================
-- 3. 처리 대상 키
-- 설명: 이번 묶음에서 처리할 구시스템 키를 담아 검증과 적재가 같은 대상을 보게 한다
-- =====================================================================================
CREATE TABLE migration_work_key (
    run_id            BIGINT       NOT NULL                               COMMENT '이관 작업 번호',
    source_table      VARCHAR(30)  NOT NULL                               COMMENT '원본 테이블',
    source_seq        INT          NOT NULL                               COMMENT '원본 순번',
    PRIMARY KEY (run_id, source_table, source_seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='이번 묶음의 처리 대상 키';

-- =====================================================================================
-- 4. 구시스템 변경 기록
-- 설명: 읽기 전환 전까지 구시스템 화면에서 생긴 등록과 수정과 삭제를 자동 기록으로 남긴다
-- =====================================================================================
CREATE TABLE legacy_change_log (
    change_id         BIGINT       NOT NULL AUTO_INCREMENT                COMMENT '처리 순서인 변경 번호',
    source_table      VARCHAR(30)  NOT NULL                               COMMENT '원본 테이블',
    source_seq        INT          NOT NULL                               COMMENT '원본 순번',
    operation         CHAR(1)      NOT NULL                               COMMENT '등록과 수정과 삭제 가운데 하나인 작업 구분',
    changed_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '바뀐 때',
    applied_run_id    BIGINT                                              COMMENT '반영한 따라잡기 작업 번호 비어 있으면 아직 반영 안 함',
    applied_at        DATETIME(3)                                         COMMENT '반영한 때',
    PRIMARY KEY (change_id),
    CONSTRAINT ck_legacy_change_operation CHECK (operation IN ('I', 'U', 'D')),
    KEY ix_legacy_change_pending (applied_run_id, change_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='구시스템 변경 기록';

-- =====================================================================================
-- 5. 이관 대조 결과
-- 설명: 원본과 새 구조의 건수와 내용 지문을 원본 테이블마다 비교해 남긴다
--       읽기 전환은 어긋난 건수가 모두 0일 때만 한다
-- =====================================================================================
CREATE TABLE migration_verify (
    verify_id         BIGINT       NOT NULL AUTO_INCREMENT                COMMENT '대조 번호',
    run_id            BIGINT       NOT NULL                               COMMENT '이관 작업 번호',
    source_table      VARCHAR(30)  NOT NULL                               COMMENT '원본 테이블',
    source_count      INT          NOT NULL                               COMMENT '오류 행을 뺀 원본 건수',
    target_count      INT          NOT NULL                               COMMENT '삭제 표시를 뺀 새 구조 건수',
    missing_count     INT          NOT NULL                               COMMENT '원본에는 있고 새 구조에는 없는 건수',
    mismatch_count    INT          NOT NULL                               COMMENT '양쪽에 다 있지만 내용 지문이 다른 건수',
    orphan_count      INT          NOT NULL                               COMMENT '원본은 지워졌는데 새 구조에 삭제 표시 없이 남은 건수',
    verified_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '대조한 때',
    PRIMARY KEY (verify_id),
    KEY ix_migration_verify_run (run_id, source_table)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='이관 대조 결과';
