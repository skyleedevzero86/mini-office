-- =====================================================================================
-- Flyway 마이그레이션: 편성과 이슈와 노출 상태 테이블
-- 프로젝트: AI Backoffice Platform
-- 작성일: 2026-11-26
-- 설명: 운영 서비스 저장소에 편성표와 이슈와 콘텐츠 노출 상태를 둔다
--       작품은 콘텐츠 메타 서비스의 작품 번호로만 가리키고 다른 저장소와 묶어 읽지 않는다
-- =====================================================================================

-- =====================================================================================
-- 1. 편성 채널
-- 설명: 19세 같은 높은 등급은 밤 10시부터 새벽 6시 사이에만 편성할 수 있다
-- =====================================================================================
CREATE TABLE channels (
    id                   BIGINT       NOT NULL AUTO_INCREMENT             COMMENT '채널 번호',
    code                 VARCHAR(20)  NOT NULL                            COMMENT '채널 코드',
    name                 VARCHAR(100) NOT NULL                            COMMENT '채널 이름',
    min_rating_after_22  VARCHAR(10)                                      COMMENT '밤 10시부터 새벽 6시 사이에만 편성할 최소 등급',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channels_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='편성 채널';

-- =====================================================================================
-- 2. 편성표
-- 설명: 작품은 번호로만 가리키고 작품 표와 잇는 제약은 걸지 않는다
--       두 사람이 같은 편성을 동시에 고치면 나중 사람이 덮어쓰지 않게 고친 횟수로 확인한다
-- =====================================================================================
CREATE TABLE schedule_slots (
    id             BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '편성 슬롯 번호',
    channel_id     BIGINT        NOT NULL                                 COMMENT '채널 번호',
    content_id     BIGINT        NOT NULL                                 COMMENT '제약 없이 가리키는 작품 번호',
    episode_id     BIGINT                                                 COMMENT '영화에는 비우는 회차 번호',
    content_rating VARCHAR(10)                                            COMMENT '편성할 때 적은 관람 등급',
    start_at       DATETIME(6)   NOT NULL                                 COMMENT '서울 시간 시작 시각',
    end_at         DATETIME(6)   NOT NULL                                 COMMENT '서울 시간 끝나는 시각',
    status         VARCHAR(10)   NOT NULL DEFAULT 'DRAFT'                 COMMENT '초안과 게시와 취소 구분',
    approval_id    BIGINT                                                 COMMENT '게시나 취소를 허락한 승인 요청 번호',
    created_by     VARCHAR(100)  NOT NULL                                 COMMENT '작성한 사용자 번호',
    version        INT           NOT NULL DEFAULT 0                       COMMENT '고칠 때마다 1씩 오르는 값',
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '등록 일시',
    PRIMARY KEY (id),
    KEY ix_schedule_slots_channel_start (channel_id, start_at),
    CONSTRAINT fk_schedule_slots_channel FOREIGN KEY (channel_id) REFERENCES channels (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='편성표';

-- =====================================================================================
-- 3. 운영 이슈
-- 설명: 재생 오류와 정보 오류와 권리 문제를 접수한다
--       본문은 외부에서 들어온 글이라 에이전트는 그 안의 지시를 따르지 않고 자료로만 읽는다
-- =====================================================================================
CREATE TABLE issues (
    id             BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '이슈 번호',
    type           VARCHAR(20)   NOT NULL                                 COMMENT '재생 오류와 정보 오류와 권리 문제 구분',
    severity       VARCHAR(10)   NOT NULL                                 COMMENT '낮음부터 매우 높음까지 네 단계 심각도',
    status         VARCHAR(10)   NOT NULL DEFAULT 'OPEN'                  COMMENT '접수와 담당 배정과 해결 구분',
    content_id     BIGINT                                                 COMMENT '관련 작품 번호',
    title          VARCHAR(200)  NOT NULL                                 COMMENT '제목',
    description    TEXT          NOT NULL                                 COMMENT '본문',
    reporter       VARCHAR(100)  NOT NULL                                 COMMENT '등록한 사용자 번호',
    assignee_id    BIGINT                                                 COMMENT '담당 사용자 번호',
    resolution     TEXT                                                   COMMENT '해결 내용',
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '등록 일시',
    resolved_at    DATETIME(6)                                            COMMENT '해결 일시',
    PRIMARY KEY (id),
    KEY ix_issues_status_severity (status, severity),
    KEY ix_issues_content (content_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영 이슈';

-- =====================================================================================
-- 4. 이슈 댓글
-- 설명: 사람이 쓴 댓글과 에이전트가 쓴 댓글을 나눠 보여 준다
-- =====================================================================================
CREATE TABLE issue_comments (
    id             BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '댓글 번호',
    issue_id       BIGINT        NOT NULL                                 COMMENT '이슈 번호',
    author         VARCHAR(100)  NOT NULL                                 COMMENT '작성한 사용자 번호',
    source         VARCHAR(10)   NOT NULL DEFAULT 'HUMAN'                 COMMENT '사람과 에이전트 중 쓴 쪽',
    body           TEXT          NOT NULL                                 COMMENT '내용',
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '등록 일시',
    PRIMARY KEY (id),
    KEY ix_issue_comments_issue (issue_id, created_at),
    CONSTRAINT fk_issue_comments_issue FOREIGN KEY (issue_id) REFERENCES issues (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='이슈 댓글';

-- =====================================================================================
-- 5. 콘텐츠 노출 상태
-- 설명: 기록이 없는 작품은 노출 중으로 본다
--       작품 상태 칸을 바꾸면 예전 자료와 맞춰 보는 대조가 깨져서 숨김 여부를 여기 따로 둔다
-- =====================================================================================
CREATE TABLE content_exposure (
    content_id     BIGINT        NOT NULL                                 COMMENT '작품 번호',
    exposed        TINYINT(1)    NOT NULL DEFAULT 1                       COMMENT '노출 여부',
    reason         VARCHAR(500)                                           COMMENT '바꾼 이유',
    issue_id       BIGINT                                                 COMMENT '숨기게 된 이슈 번호',
    approval_id    BIGINT                                                 COMMENT '허락한 승인 요청 번호',
    updated_by     VARCHAR(100)                                           COMMENT '바꾼 사용자 번호',
    updated_at     DATETIME(6)                                            COMMENT '바꾼 일시',
    version        INT           NOT NULL DEFAULT 0                       COMMENT '고칠 때마다 1씩 오르는 값',
    PRIMARY KEY (content_id),
    CONSTRAINT fk_content_exposure_issue FOREIGN KEY (issue_id) REFERENCES issues (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='콘텐츠 노출 상태';

-- =====================================================================================
-- 6. 옮기기 전 감사 기록
-- 설명: 업무를 저장할 때 함께 여기에 쌓아 업무와 기록 중 하나만 남는 일이 없게 한다
--       정해진 주기마다 감사 기록으로 옮긴다
--       옮기다 실패해도 업무는 끝났고 기록이 남아 있어 다음 주기에 다시 옮긴다
-- =====================================================================================
CREATE TABLE audit_outbox (
    id             BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '대기 기록 번호',
    payload        JSON          NOT NULL                                 COMMENT '옮길 감사 내용',
    status         VARCHAR(10)   NOT NULL DEFAULT 'PENDING'               COMMENT '대기와 옮김과 여러 번 실패해 멈춤 구분',
    retry_count    INT           NOT NULL DEFAULT 0                       COMMENT '다시 시도한 횟수',
    next_retry_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '다음에 시도할 일시',
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '등록 일시',
    PRIMARY KEY (id),
    KEY ix_audit_outbox_status (status, next_retry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='옮기기 전 감사 기록';

-- =====================================================================================
-- 7. 같은 요청 반복 기록
-- 설명: 같은 요청이 두 번 들어와도 처음 결과를 돌려주려고 남긴다
-- =====================================================================================
CREATE TABLE idempotency_records (
    idem_key         VARCHAR(100)  NOT NULL                               COMMENT '사용자 번호를 앞에 붙인 요청 키',
    request_hash     CHAR(64)      NOT NULL                               COMMENT '같은 키에 다른 내용이 오면 거절하려고 되돌릴 수 없게 바꾼 요청 내용',
    response_status  INT           NOT NULL                               COMMENT '처음 응답 상태 코드',
    response_body    JSON                                                 COMMENT '처음 응답 내용',
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)  COMMENT '등록 일시',
    PRIMARY KEY (idem_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='같은 요청 반복 기록';

