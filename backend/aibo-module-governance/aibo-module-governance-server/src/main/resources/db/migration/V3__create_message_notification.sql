-- =====================================================================================
-- Flyway 마이그레이션: 메시지와 알림 테이블
-- 프로젝트: AI Backoffice Platform
-- 작성일: 2026-11-29
-- 설명: 사용자끼리 주고받는 메시지와 승인과 이슈 알림을 둔다
--       알림은 감사 기록을 받을 때 함께 만든다
--       화면은 15초마다 들어온 메시지와 알림을 확인한다
-- =====================================================================================

-- =====================================================================================
-- 1. 메시지
-- 설명: 한 사람이 다른 한 사람에게 보내는 글을 둔다
--       받은 사람이 열어 보면 읽은 시각을 남긴다
-- =====================================================================================
CREATE TABLE messages (
    id             BIGINT        NOT NULL AUTO_INCREMENT                  COMMENT '메시지 번호',
    sender_id      VARCHAR(100)  NOT NULL                                 COMMENT '보낸 사용자 번호',
    sender_name    VARCHAR(100)  NOT NULL                                 COMMENT '보낸 사람 이름',
    recipient_id   VARCHAR(100)  NOT NULL                                 COMMENT '받는 사용자 번호',
    body           TEXT          NOT NULL                                 COMMENT '내용',
    read_at        DATETIME(6)                                            COMMENT '받은 사람이 읽은 일시',
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)    COMMENT '보낸 일시',
    PRIMARY KEY (id),
    KEY ix_messages_recipient (recipient_id, read_at, created_at),
    KEY ix_messages_sender (sender_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='사용자끼리 주고받는 메시지';

-- =====================================================================================
-- 2. 알림
-- 설명: 받는 사람이 정해진 알림은 받는 사용자 번호를 채운다
--       승인 요청처럼 권한이 있는 사람 모두가 받을 알림은 필요한 권한과 채널만 넣고 받는 사람은 비워 둔다
-- =====================================================================================
CREATE TABLE notifications (
    id                 BIGINT        NOT NULL AUTO_INCREMENT              COMMENT '알림 번호',
    kind               VARCHAR(30)   NOT NULL                             COMMENT '알림 종류',
    title              VARCHAR(300)  NOT NULL                             COMMENT '화면에 보이는 알림 문장',
    recipient_id       VARCHAR(100)                                       COMMENT '받는 사용자 번호',
    target_permission  VARCHAR(50)                                        COMMENT '받는 사람에게 필요한 권한',
    target_channel     VARCHAR(50)                                        COMMENT '받는 사람이 맡아야 하는 채널',
    exclude_user_id    VARCHAR(100)                                       COMMENT '알림을 일으켜 받지 않는 본인 번호',
    resource_type      VARCHAR(50)                                        COMMENT '승인이나 이슈 중 대상 종류',
    resource_id        VARCHAR(100)                                       COMMENT '대상 번호',
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '만든 일시',
    PRIMARY KEY (id),
    KEY ix_notifications_recipient (recipient_id, created_at),
    KEY ix_notifications_permission (target_permission, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='승인과 이슈 알림';

-- =====================================================================================
-- 3. 알림 읽음
-- 설명: 한 알림을 여러 사람이 받을 수 있어서 읽은 기록은 사람마다 따로 남긴다
-- =====================================================================================
CREATE TABLE notification_reads (
    notification_id    BIGINT        NOT NULL                             COMMENT '알림 번호',
    user_id            VARCHAR(100)  NOT NULL                             COMMENT '읽은 사용자 번호',
    read_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '읽은 일시',
    PRIMARY KEY (notification_id, user_id),
    KEY ix_notification_reads_user (user_id),
    CONSTRAINT fk_notification_reads_notification FOREIGN KEY (notification_id) REFERENCES notifications (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='사람마다 남기는 알림 읽음 기록';
