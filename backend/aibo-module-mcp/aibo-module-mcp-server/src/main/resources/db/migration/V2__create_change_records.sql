-- =====================================================================================
-- Flyway 마이그레이션: 되돌리기용 변경 기록 테이블
-- 프로젝트: AI Backoffice Platform
-- 작성일: 2026-12-02
-- 설명: 툴로 바꾼 값을 나중에 승인을 거쳐 되돌릴 수 있게 바꾸기 전 값과 바꾼 뒤 값을 남긴다
-- =====================================================================================

-- =====================================================================================
-- 1. 되돌리기용 변경 기록
-- 설명: 편성 게시와 작품 숨김과 외부 번호 연결과 현지화 수정을 실행하면 바꾸기 전 값과 바꾼 뒤 값을 한 줄로 남긴다
--       되돌릴 때 지금 값이 바꾼 뒤 값과 다르면 되돌리지 않는다
--       한 기록은 한 번만 되돌린다
--       되돌린 승인 번호가 채워진 기록은 되돌린 기록으로 본다
-- =====================================================================================
CREATE TABLE change_records (
    id                       BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '변경 기록 번호',
    approval_id              BIGINT                                                 COMMENT '바꾸기를 허락한 승인 요청 번호',
    tool_name                VARCHAR(60)   NOT NULL                                 COMMENT '값을 바꾼 툴 이름',
    target_type              VARCHAR(30)   NOT NULL                                 COMMENT '편성과 노출과 외부 번호와 현지화 중 바뀐 대상 종류',
    target_id                VARCHAR(100)  NOT NULL                                 COMMENT '바뀐 대상 번호',
    scope_channel            VARCHAR(20)                                            COMMENT '대상 채널',
    required_permission      VARCHAR(50)   NOT NULL                                 COMMENT '바꿀 때와 되돌릴 때 필요한 권한',
    before_value             JSON                                                   COMMENT '바꾸기 전 값',
    after_value              JSON          NOT NULL                                 COMMENT '바꾼 뒤 값',
    changed_by               VARCHAR(100)  NOT NULL                                 COMMENT '바꾸기를 요청한 사용자 번호',
    reverted_by_approval_id  BIGINT                                                 COMMENT '되돌리기를 허락한 승인 요청 번호',
    reverted_at              DATETIME(6)                                            COMMENT '되돌린 일시',
    created_at               DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '기록한 일시',
    PRIMARY KEY (id),
    UNIQUE KEY uk_change_records_approval (approval_id),
    KEY ix_change_records_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='되돌리기용 변경 기록';
