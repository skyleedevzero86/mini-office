-- =====================================================================================
-- Flyway 마이그레이션: 테이블
-- 프로젝트: AI Backoffice Platform
-- 마이그레이션 버전: V3
-- 작성일: 2026-11-28
-- 설명: 직원이 스스로 회원 가입을 하고 관리자가 회원을 관리할 수 있게 사용자 정보를 늘린다.
--       사원번호, 연락처, 직급과 가입을 승인한 날짜, 탈퇴한 날짜를 저장할 칸을 새로 만든다.
--       가입한 직원은 승인 대기 상태로 들어오고, 관리자가 승인해야 로그인할 수 있다
-- =====================================================================================

-- =====================================================================================
-- 1. 사용자
-- 설명: 같은 사원번호로 두 사람이 가입할 수 없게 막는다.
--       처음부터 있던 데모 계정은 사원번호가 없어도 그대로 쓸 수 있다
-- =====================================================================================
ALTER TABLE users
    ADD COLUMN employee_no   VARCHAR(30)                                  COMMENT '사원번호. 겹칠 수 없다' AFTER name,
    ADD COLUMN phone         VARCHAR(20)                                  COMMENT '연락처' AFTER employee_no,
    ADD COLUMN position      VARCHAR(50)                                  COMMENT '직급' AFTER phone,
    ADD COLUMN approved_at   DATETIME(6)                                  COMMENT '가입 승인 일시' AFTER created_at,
    ADD COLUMN withdrawn_at  DATETIME(6)                                  COMMENT '탈퇴 일시' AFTER approved_at,
    MODIFY COLUMN status     VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE'      COMMENT 'PENDING 승인 대기, ACTIVE 사용 중, SUSPENDED 정지, LOCKED 잠김, WITHDRAWN 탈퇴',
    ADD UNIQUE KEY uk_users_employee_no (employee_no);
