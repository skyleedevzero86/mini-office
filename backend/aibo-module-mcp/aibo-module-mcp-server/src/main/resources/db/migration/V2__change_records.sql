-- =====================================================================================
-- Flyway 마이그레이션: 테이블
-- 프로젝트: AI Backoffice Platform
-- 마이그레이션 버전: V2
-- 작성일: 2026-12-02
-- 설명: mcp_db 스키마. 툴로 바꾼 값을 나중에 승인을 거쳐 되돌릴 수 있도록 바꾸기 전 값과 바꾼 뒤 값을 남긴다
-- =====================================================================================

-- =====================================================================================
-- 1. 되돌리기용 변경 기록
-- 설명: 편성 게시, 작품 숨김, 외부 ID 연결, 현지화 수정을 실행하면 바꾸기 전 값과 바꾼 뒤 값을 한 줄로 남긴다.
--       되돌릴 때는 지금 값이 바꾼 뒤 값과 같은지 먼저 보고, 다르면 되돌리지 않는다.
--       한 기록은 한 번만 되돌린다. 되돌린 승인 번호가 채워져 있으면 이미 되돌린 기록이다
-- =====================================================================================
CREATE TABLE change_records (
    id                       BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '변경 기록 번호',
    approval_id              BIGINT                                                 COMMENT '바꾸기를 허락한 승인 요청 번호. 승인 없이 바로 바꾼 경우는 비어 있다',
    tool_name                VARCHAR(60)   NOT NULL                                 COMMENT '값을 바꾼 툴 이름',
    target_type              VARCHAR(30)   NOT NULL                                 COMMENT '바뀐 대상 종류. SLOT, EXPOSURE, EXTERNAL_ID, LOCALIZATION',
    target_id                VARCHAR(100)  NOT NULL                                 COMMENT '바뀐 대상 번호',
    scope_channel            VARCHAR(20)                                            COMMENT '대상 채널. 채널이 없는 대상은 비어 있다',
    required_permission      VARCHAR(50)   NOT NULL                                 COMMENT '처음 바꿀 때 필요했던 권한. 되돌릴 때도 같은 권한이 있어야 한다',
    before_value             JSON                                                   COMMENT '바꾸기 전 값',
    after_value              JSON          NOT NULL                                 COMMENT '바꾼 뒤 값',
    changed_by               VARCHAR(100)  NOT NULL                                 COMMENT '바꾸기를 요청한 사용자 번호',
    reverted_by_approval_id  BIGINT                                                 COMMENT '되돌리기를 허락한 승인 요청 번호. 비어 있으면 아직 되돌리지 않았다',
    reverted_at              DATETIME(6)                                            COMMENT '되돌린 일시',
    created_at               DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '기록한 일시',
    PRIMARY KEY (id),
    UNIQUE KEY uk_change_records_approval (approval_id),
    KEY ix_change_records_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='되돌리기용 변경 기록';
