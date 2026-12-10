-- =====================================================================================
-- Flyway 마이그레이션: 공지 첨부 파일
-- 프로젝트: AI Backoffice Platform
-- 마이그레이션 버전: V9
-- 작성일: 2026-12-09
-- 설명: 공지에 올린 파일의 저장 위치와 정보를 담는다. 파일 자체는 파일 저장소에 두고 여기에는 위치만 적는다
-- =====================================================================================

-- =====================================================================================
-- 1. 공지 첨부
-- 설명: 공지마다 올린 파일의 저장소 위치, 이름, 종류, 크기, 올린 사람을 남긴다
-- =====================================================================================
CREATE TABLE notice_attachments (
    id             BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '첨부 번호',
    notice_id      BIGINT        NOT NULL                                 COMMENT '공지 번호',
    object_key     VARCHAR(300)  NOT NULL                                 COMMENT '파일 저장소 안의 위치',
    file_name      VARCHAR(200)  NOT NULL                                 COMMENT '파일 이름',
    content_type   VARCHAR(100)  NOT NULL                                 COMMENT '파일 종류',
    size_bytes     BIGINT        NOT NULL                                 COMMENT '파일 크기',
    uploaded_by    VARCHAR(100)  NOT NULL                                 COMMENT '올린 사용자 번호',
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '등록 일시',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notice_attachments_key (object_key),
    KEY ix_notice_attachments_notice (notice_id, created_at),
    CONSTRAINT fk_notice_attachments_notice FOREIGN KEY (notice_id) REFERENCES notices (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='공지 첨부';
