# Changelog

## [Unreleased](https://github.com/skyleedevzero86/mini-office/compare/master...chor/dev) (2026-12-02)

chor/dev 에 합쳐졌고 master 에는 아직 들어가지 않은 변경입니다.

### Features

* **common:** 오류 코드, 권한 코드, 감사 이벤트, 공통 응답 ([397b81b](https://github.com/skyleedevzero86/mini-office/commit/397b81b))
* **starter-web:** 전역 오류 응답, 추적 번호, 목록 규칙 ([ddb8027](https://github.com/skyleedevzero86/mini-office/commit/ddb8027))
* **starter-security:** JWT 검증, 권한 검사, 담당 채널 검사 ([fd42d68](https://github.com/skyleedevzero86/mini-office/commit/fd42d68))
* **starter-audit:** 감사 기록 outbox 저장과 재전송 ([340402f](https://github.com/skyleedevzero86/mini-office/commit/340402f))
* **starter-redis:** 토큰 차단, 권한 버전, 요청 횟수 제한 ([1c6ce82](https://github.com/skyleedevzero86/mini-office/commit/1c6ce82))
* **auth:** 로그인, RS256 토큰 발급, 역할과 담당 채널, 서비스 토큰 ([f4ad79c](https://github.com/skyleedevzero86/mini-office/commit/f4ad79c))
* **gateway:** JWT 검증, 라우팅, 내부 주소 차단, content-meta 토큰 교환 ([2480bdd](https://github.com/skyleedevzero86/mini-office/commit/2480bdd))
* **governance:** 모듈 뼈대와 governance_db 스키마 ([fe4b5fc](https://github.com/skyleedevzero86/mini-office/commit/fe4b5fc))
* **operation:** 모듈 뼈대와 operation_db 스키마 ([a2bf81f](https://github.com/skyleedevzero86/mini-office/commit/a2bf81f))
* **mcp:** 모듈 뼈대와 mcp_db 스키마 ([6566e30](https://github.com/skyleedevzero86/mini-office/commit/6566e30))
* **agent:** 모듈 뼈대와 agent_db 스키마 ([5ea8b04](https://github.com/skyleedevzero86/mini-office/commit/5ea8b04))
* **frontend:** content-meta 화면과 /bo 백오피스 화면 ([522334c](https://github.com/skyleedevzero86/mini-office/commit/522334c))
* **operation:** 편성 초안, 충돌 검사, 승인 게시와 취소 ([#3](https://github.com/skyleedevzero86/mini-office/pull/3)) ([b2cefc4](https://github.com/skyleedevzero86/mini-office/commit/b2cefc4))
* **operation:** 운영 이슈, 콘텐츠 노출 상태, 대시보드 요약 ([#4](https://github.com/skyleedevzero86/mini-office/pull/4)) ([60a35f2](https://github.com/skyleedevzero86/mini-office/commit/60a35f2))
* **file:** 파일 저장 모듈과 이슈 첨부 ([#5](https://github.com/skyleedevzero86/mini-office/pull/5)) ([c6ee0b1](https://github.com/skyleedevzero86/mini-office/commit/c6ee0b1))
* **governance:** 툴 정책과 승인 요청 흐름 ([#17](https://github.com/skyleedevzero86/mini-office/pull/17)) ([1b1abd6](https://github.com/skyleedevzero86/mini-office/commit/1b1abd6))
* **governance:** 감사 기록 받기, 검색, 내보내기, 자동화 후보 ([#19](https://github.com/skyleedevzero86/mini-office/pull/19)) ([4f20826](https://github.com/skyleedevzero86/mini-office/commit/4f20826))
* **mcp:** MCP 서버 기반, 툴 노출 규칙, 승인 뒤 실행 ([#22](https://github.com/skyleedevzero86/mini-office/pull/22)) ([b19c408](https://github.com/skyleedevzero86/mini-office/commit/b19c408))
* **mcp:** MCP 툴 26개 ([#24](https://github.com/skyleedevzero86/mini-office/pull/24)) ([9199854](https://github.com/skyleedevzero86/mini-office/commit/9199854))
* **agent:** 대화 API, 툴 호출 반복, 실시간 응답 ([#26](https://github.com/skyleedevzero86/mini-office/pull/26)) ([8f6ac22](https://github.com/skyleedevzero86/mini-office/commit/8f6ac22))
* 백오피스 주소를 gateway로 나누고 승인 요청 인자 맞춤 ([#29](https://github.com/skyleedevzero86/mini-office/pull/29)) ([a9134a1](https://github.com/skyleedevzero86/mini-office/commit/a9134a1))
* **frontend:** 초안 작성 창과 슬롯 상세 창 다시 정리 ([#30](https://github.com/skyleedevzero86/mini-office/pull/30)) ([4b293c4](https://github.com/skyleedevzero86/mini-office/commit/4b293c4))
* **frontend:** 이슈, 승인함, 감사 로그, 툴 정책, 자동화 후보 화면 ([#30](https://github.com/skyleedevzero86/mini-office/pull/30)) ([5f83429](https://github.com/skyleedevzero86/mini-office/commit/5f83429))
* **mcp:** 승인한 변경을 다시 승인을 거쳐 되돌리는 revert_change 툴과 변경 기록 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* **operation:** 게시한 편성을 초안으로 되돌리는 주소 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* **auth:** 회원 가입, 승인 대기, 관리자 회원 관리와 본인 탈퇴 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* **governance:** 사용자끼리 메시지, 승인과 이슈 알림 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* **frontend:** 회원가입, 회원 관리, 메시지와 알림 화면, 종 표시 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* **operation, governance:** 하루 한 번 상태 어긋남 점검과 자동화 후보 연결 ([7a7caad](https://github.com/skyleedevzero86/mini-office/commit/7a7caad))
* **mcp:** TMDB 연결 후보를 근거와 함께 제안하고 보류나 추천과 다른 ID는 승인 요청을 만들지 않음 ([7a7caad](https://github.com/skyleedevzero86/mini-office/commit/7a7caad))

### Bug Fixes

* **gateway:** 오류 응답 추적 번호와 연동 실패 오류 ([#20](https://github.com/skyleedevzero86/mini-office/pull/20)) ([48b3fcc](https://github.com/skyleedevzero86/mini-office/commit/48b3fcc))
* **mcp:** 숨기기 툴 issueId 필수, 미리 확인에서 이슈 존재 확인 ([#24](https://github.com/skyleedevzero86/mini-office/pull/24)) ([b3852ce](https://github.com/skyleedevzero86/mini-office/commit/b3852ce))
* **frontend:** 메뉴 옛 사용법 경고 제거, 콘텐츠 읽기 전환 안내, 첨부 저장소 안내 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* **mcp:** TV 후보 검색이 영화로 검색되던 문제 ([7a7caad](https://github.com/skyleedevzero86/mini-office/commit/7a7caad))
* .gitignore 누락 항목 추가 ([6465772](https://github.com/skyleedevzero86/mini-office/commit/6465772))

### Code Refactoring

* 감사 기록 starter, governance, operation, agent 저장을 JdbcTemplate에서 MyBatis로 바꿈 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))

### Build

* Kotlin 서비스 공통 빌드 설정과 버전 BOM 추가 ([3b5c132](https://github.com/skyleedevzero86/mini-office/commit/3b5c132))

### Tests

* 기존 content-meta-migration 통합 테스트 추가 ([a94c0a2](https://github.com/skyleedevzero86/mini-office/commit/a94c0a2))
* **starter-audit:** 감사 기록 재전송 규칙 단위 테스트 ([4e4740d](https://github.com/skyleedevzero86/mini-office/commit/4e4740d))
* **auth:** 토큰 발급과 검증 단위 테스트 ([f32d39e](https://github.com/skyleedevzero86/mini-office/commit/f32d39e))
* 7단계 필수 통합 테스트와 담당 채널 경계 테스트 ([640d4eb](https://github.com/skyleedevzero86/mini-office/commit/640d4eb))
* 통합 테스트 준비 코드를 테스트용 MyBatis mapper로 바꿈 ([7a7caad](https://github.com/skyleedevzero86/mini-office/commit/7a7caad))

## master (2026-11-27)

master 에 들어가 있는 초기 설정입니다.

### Features

* 커밋방지처리 ([7080ebd](https://github.com/skyleedevzero86/mini-office/commit/7080ebd))
* 배포 및 알람설정하기위해 셋팅 ([00cf9cc](https://github.com/skyleedevzero86/mini-office/commit/00cf9cc))
