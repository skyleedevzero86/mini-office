-- =====================================================================================
-- 로컬 compose 초기화: 스키마
-- 프로젝트: AI Backoffice Platform
-- 작성일: 2026-12-02
-- 설명: compose로 MySQL을 처음 띄울 때 서비스마다 쓰는 스키마를 만든다.
--       표와 기준 데이터는 각 서비스가 뜰 때 Flyway로 만든다
-- =====================================================================================

-- =====================================================================================
-- 1. 서비스 스키마
-- 설명: 서비스 하나가 스키마 하나를 쓴다. 다른 서비스의 스키마는 읽지 않는다
-- =====================================================================================
CREATE DATABASE IF NOT EXISTS content_meta CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS operation_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS governance_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS agent_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS mcp_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
