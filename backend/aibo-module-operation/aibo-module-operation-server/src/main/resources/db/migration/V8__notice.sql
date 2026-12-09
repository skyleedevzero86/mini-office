-- =====================================================================================
-- Flyway 마이그레이션: 공지사항
-- 프로젝트: AI Backoffice Platform
-- 마이그레이션 버전: V8
-- 작성일: 2026-12-09
-- 설명: 관리자가 쓰는 공지사항을 담는다. 공지마다 백오피스에만 보일지 content-meta 화면까지 보일지 고른다.
--       지운 공지는 행을 없애지 않고 지운 일시만 적어 기록을 남긴다
-- =====================================================================================

-- =====================================================================================
-- 1. 공지사항
-- 설명: 공지 제목, 본문, 보이는 곳, 맨 위 고정 여부, 쓴 사람을 담는다
-- =====================================================================================
CREATE TABLE notices (
    id           BIGINT        NOT NULL AUTO_INCREMENT               COMMENT '공지 번호',
    title        VARCHAR(200)  NOT NULL                              COMMENT '제목',
    body         TEXT          NOT NULL                              COMMENT '본문',
    audience     VARCHAR(10)   NOT NULL DEFAULT 'BACKOFFICE'         COMMENT 'BACKOFFICE 백오피스에만 보임, ALL content-meta 화면까지 보임',
    pinned       TINYINT(1)    NOT NULL DEFAULT 0                    COMMENT '맨 위 고정 여부',
    author_id    VARCHAR(100)  NOT NULL                              COMMENT '쓴 사람 번호',
    author_name  VARCHAR(100)  NOT NULL                              COMMENT '쓴 사람 이름',
    created_at   DATETIME(6)   NOT NULL                              COMMENT '쓴 일시',
    updated_at   DATETIME(6)   NOT NULL                              COMMENT '마지막으로 고친 일시',
    deleted_at   DATETIME(6)                                         COMMENT '지운 일시. 비어 있으면 보이는 공지',
    PRIMARY KEY (id),
    KEY ix_notices_list (deleted_at, pinned, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='공지사항';
