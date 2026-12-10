-- =====================================================================================
-- Flyway 마이그레이션: 기준 데이터
-- 프로젝트: AI Backoffice Platform
-- 마이그레이션 버전: V9
-- 작성일: 2026-12-11
-- 설명: TMDB 값과 내부 값을 견주는 툴, 함께 출연한 배우를 읽는 툴, 배우 출연작을 읽는 툴의 정책을 넣는다
-- =====================================================================================

-- =====================================================================================
-- 1. 툴 정책
-- 설명: 세 툴 모두 읽기만 하므로 작품 읽기 권한만 있으면 승인 없이 부른다
-- =====================================================================================
INSERT INTO tool_policies (tool_name, domain, risk_level, required_permission, enabled, approval_ttl_minutes) VALUES
    ('content_compare_tmdb',        'content',    'READ',       'content:read',       1, 0),
    ('content_get_co_stars',        'content',    'READ',       'content:read',       1, 0),
    ('content_get_person_credits',  'content',    'READ',       'content:read',       1, 0);
