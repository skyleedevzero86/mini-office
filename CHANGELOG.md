# Changelog

## 0.1.0 · 2026-12-10

chor/dev를 master에 합친 첫 릴리즈입니다.

### Features

* **common:** 오류 코드 · 권한 코드 · 감사 이벤트 · 공통 응답 [397b81b]
* **starter-web:** 전역 오류 응답 · 추적 번호 · 목록 규칙 [ddb8027]
* **starter-security:** JWT 검증 · 권한 검사 · 담당 채널 검사 [fd42d68]
* **starter-audit:** 감사 기록 outbox 저장과 재전송 [340402f]
* **starter-redis:** 토큰 차단 · 권한 버전 · 요청 횟수 제한 [1c6ce82]
* **auth:** 로그인 · RS256 토큰 발급 · 역할과 담당 채널 · 서비스 토큰 [f4ad79c]
* **gateway:** JWT 검증 · 라우팅 · 내부 주소 차단 · content-meta 토큰 교환 [2480bdd]
* **governance:** 모듈 뼈대와 governance_db 스키마 [fe4b5fc]
* **operation:** 모듈 뼈대와 operation_db 스키마 [a2bf81f]
* **mcp:** 모듈 뼈대와 mcp_db 스키마 [6566e30]
* **agent:** 모듈 뼈대와 agent_db 스키마 [5ea8b04]
* **frontend:** content-meta 화면과 /bo 백오피스 화면 [522334c]
* **operation:** 편성 초안 · 충돌 검사 · 승인 게시와 취소 [#3] [b2cefc4]
* **operation:** 운영 이슈 · 콘텐츠 노출 상태 · 대시보드 요약 [#4] [60a35f2]
* **file:** 파일 저장 모듈과 이슈 첨부 [#5] [c6ee0b1]
* **governance:** 툴 정책과 승인 요청 흐름 [#17] [1b1abd6]
* **governance:** 감사 기록 받기 · 검색 · 내보내기 · 자동화 후보 [#19] [4f20826]
* **mcp:** MCP 서버 기반 · 툴 노출 규칙 · 승인 뒤 실행 [#22] [b19c408]
* **mcp:** MCP 툴 26개 [#24] [9199854]
* **agent:** 대화 API · 툴 호출 반복 · 실시간 응답 [#26] [8f6ac22]
* 백오피스 주소를 gateway로 나누고 승인 요청 인자 맞춤 [#29] [a9134a1]
* **frontend:** 초안 작성 창과 슬롯 상세 창 다시 정리 [#30] [4b293c4]
* **frontend:** 이슈 · 승인함 · 감사 로그 · 툴 정책 · 자동화 후보 화면 [#30] [5f83429]
* **mcp:** 승인한 변경을 다시 승인을 거쳐 되돌리는 revert_change 툴과 변경 기록 [640d4eb]
* **operation:** 게시한 편성을 초안으로 되돌리는 주소 [640d4eb]
* **auth:** 회원 가입 · 승인 대기 · 관리자 회원 관리와 본인 탈퇴 [640d4eb]
* **governance:** 사용자끼리 메시지 · 승인과 이슈 알림 [640d4eb]
* **frontend:** 회원가입 · 회원 관리 · 메시지와 알림 화면 · 종 표시 [640d4eb]
* **operation · governance:** 하루 한 번 상태 어긋남 점검과 자동화 후보 연결 [7a7caad]
* **mcp:** TMDB 연결 후보를 근거와 함께 제안하고 보류나 추천과 다른 ID는 승인 요청을 만들지 않음 [7a7caad]
* **content-meta:** 서비스별 Swagger 문서 설명 보강 [6083f3b]
* **gateway:** 서비스별 API 문서를 한 화면에 모음 [5b30f86]
* **operation:** 이슈를 채널별로 거름 [6083f3b]
* **mcp:** TMDB 연결 후보 찾기 보강 [6083f3b]
* 서비스 Discord 알림 [6083f3b]
* **operation:** 같은 첨부를 두 번 올려도 한 번만 저장 [0ed63f1]
* **operation:** 편성 승인 때 담당 채널 확인 [0ed63f1]
* **agent:** AI 상담을 켜고 끄는 스위치와 운영 시간 [c437747]
* **agent:** 토큰 한도를 모델마다 따로 셈 [c437747]
* **governance:** 승인 실행 직전에 권한과 충돌을 다시 확인 [37b9510]
* **operation:** 긴급 편성 승인과 담당자 권한 검사 [37b9510]
* **gateway:** Redis 장애 때 서명 검사만으로 통과 [6d0dfd7]
* **frontend:** 콘텐츠 통계 메뉴와 대시보드 차트 [81a5675]
* **frontend:** 화면 위치 표시와 카드 높이 맞춤 [81a5675]
* **gateway:** Redis 대기 시간 2초 [81a5675]
* **frontend:** content-meta 화면 문구를 운영 부서가 아는 말로 바꿈 [d24511a]
* **operation:** 운영 열쇠 발급과 폐기 [dd19b68]
* **operation:** 공지사항 고정과 첨부 [dd19b68]
* **content-meta:** 빠진 회차 찾기와 승인 뒤 넣기 [dd19b68]
* **frontend:** 승인 통계와 모니터링 차트 [dd19b68]
* **frontend:** 휴대폰과 태블릿 화면 크기에 맞춤 [02d7f80]
* **gateway:** 작품 정보 직접 수정 요청 막기 [02d7f80]
* **frontend:** 로그인한 사람에게만 수정 버튼 보이기 [02d7f80]
* **frontend:** 작품 상세 화면 개편 [e264c3b]
* **content-meta:** 한국어 예고편을 먼저 가져옴 [e264c3b]
* **frontend:** 로그인하지 않으면 저장 막기 [e264c3b]
* **content-meta:** TMDB 출연진 표와 저장 프로시저 [f5db692]
* **content-meta:** TMDB 출연진과 제작진 가져오기 [f5db692]

### Bug Fixes

* **gateway:** 오류 응답 추적 번호와 연동 실패 오류 [#20] [48b3fcc]
* **mcp:** 숨기기 툴 issueId 필수 · 미리 확인에서 이슈 존재 확인 [#24] [b3852ce]
* **frontend:** 메뉴 옛 사용법 경고 제거 · 콘텐츠 읽기 전환 안내 · 첨부 저장소 안내 [640d4eb]
* **mcp:** TV 후보 검색이 영화로 검색되던 문제 [7a7caad]
* .gitignore 누락 항목 추가 [6465772]
* **gateway:** 폐기한 토큰이 통과하던 문제 [223e569]
* **governance:** 툴 정책을 바꿔도 바로 적용되지 않던 문제 [223e569]
* **operation:** 되돌리기 요청 경로 제한 [223e569]
* **frontend:** nginx에서 api로 연결되지 않던 문제 [223e569]
* **frontend:** nginx에서 화면 주소가 끝없이 넘어가던 문제 [6d0dfd7]
* CI에서 pnpm 설치가 실패하던 문제 [2fce7f1]
* Discord 알림에 보낸 사람 이름이 빠진 문제 [2fce7f1]
* **content-meta:** 시리즈 제작진이 500줄에서 잘리던 문제 [5a2b55f]
* **frontend:** 화면 문구의 괄호와 어려운 말 정리 [5a2b55f]

### Code Refactoring

* 감사 기록 starter · governance · operation · agent 저장을 JdbcTemplate에서 MyBatis로 바꿈 [640d4eb]

### Build

* Kotlin 서비스 공통 빌드 설정과 버전 BOM 추가 [3b5c132]
* Dockerfile과 CI 통합 테스트 [5ac9787]
* Discord 알림과 서버 상태판 [5ac9787]

### Tests

* 기존 content-meta-migration 통합 테스트 추가 [a94c0a2]
* **starter-audit:** 감사 기록 재전송 규칙 단위 테스트 [4e4740d]
* **auth:** 토큰 발급과 검증 단위 테스트 [f32d39e]
* 7단계 필수 통합 테스트와 담당 채널 경계 테스트 [640d4eb]
* 통합 테스트 준비 코드를 테스트용 MyBatis mapper로 바꿈 [7a7caad]

### Documentation

* README를 새 양식으로 고침 [84515f2]

## 초기 설정 · 2026-11-27

master에 처음 넣은 설정입니다.

### Features

* 커밋방지처리 [7080ebd]
* 배포 및 알람설정하기위해 셋팅 [00cf9cc]

[397b81b]: https://github.com/skyleedevzero86/mini-office/commit/397b81b
[ddb8027]: https://github.com/skyleedevzero86/mini-office/commit/ddb8027
[fd42d68]: https://github.com/skyleedevzero86/mini-office/commit/fd42d68
[340402f]: https://github.com/skyleedevzero86/mini-office/commit/340402f
[1c6ce82]: https://github.com/skyleedevzero86/mini-office/commit/1c6ce82
[f4ad79c]: https://github.com/skyleedevzero86/mini-office/commit/f4ad79c
[2480bdd]: https://github.com/skyleedevzero86/mini-office/commit/2480bdd
[fe4b5fc]: https://github.com/skyleedevzero86/mini-office/commit/fe4b5fc
[a2bf81f]: https://github.com/skyleedevzero86/mini-office/commit/a2bf81f
[6566e30]: https://github.com/skyleedevzero86/mini-office/commit/6566e30
[5ea8b04]: https://github.com/skyleedevzero86/mini-office/commit/5ea8b04
[522334c]: https://github.com/skyleedevzero86/mini-office/commit/522334c
[#3]: https://github.com/skyleedevzero86/mini-office/pull/3
[b2cefc4]: https://github.com/skyleedevzero86/mini-office/commit/b2cefc4
[#4]: https://github.com/skyleedevzero86/mini-office/pull/4
[60a35f2]: https://github.com/skyleedevzero86/mini-office/commit/60a35f2
[#5]: https://github.com/skyleedevzero86/mini-office/pull/5
[c6ee0b1]: https://github.com/skyleedevzero86/mini-office/commit/c6ee0b1
[#17]: https://github.com/skyleedevzero86/mini-office/pull/17
[1b1abd6]: https://github.com/skyleedevzero86/mini-office/commit/1b1abd6
[#19]: https://github.com/skyleedevzero86/mini-office/pull/19
[4f20826]: https://github.com/skyleedevzero86/mini-office/commit/4f20826
[#22]: https://github.com/skyleedevzero86/mini-office/pull/22
[b19c408]: https://github.com/skyleedevzero86/mini-office/commit/b19c408
[#24]: https://github.com/skyleedevzero86/mini-office/pull/24
[9199854]: https://github.com/skyleedevzero86/mini-office/commit/9199854
[#26]: https://github.com/skyleedevzero86/mini-office/pull/26
[8f6ac22]: https://github.com/skyleedevzero86/mini-office/commit/8f6ac22
[#29]: https://github.com/skyleedevzero86/mini-office/pull/29
[a9134a1]: https://github.com/skyleedevzero86/mini-office/commit/a9134a1
[#30]: https://github.com/skyleedevzero86/mini-office/pull/30
[4b293c4]: https://github.com/skyleedevzero86/mini-office/commit/4b293c4
[5f83429]: https://github.com/skyleedevzero86/mini-office/commit/5f83429
[640d4eb]: https://github.com/skyleedevzero86/mini-office/commit/640d4eb
[7a7caad]: https://github.com/skyleedevzero86/mini-office/commit/7a7caad
[#20]: https://github.com/skyleedevzero86/mini-office/pull/20
[48b3fcc]: https://github.com/skyleedevzero86/mini-office/commit/48b3fcc
[b3852ce]: https://github.com/skyleedevzero86/mini-office/commit/b3852ce
[6465772]: https://github.com/skyleedevzero86/mini-office/commit/6465772
[3b5c132]: https://github.com/skyleedevzero86/mini-office/commit/3b5c132
[a94c0a2]: https://github.com/skyleedevzero86/mini-office/commit/a94c0a2
[4e4740d]: https://github.com/skyleedevzero86/mini-office/commit/4e4740d
[f32d39e]: https://github.com/skyleedevzero86/mini-office/commit/f32d39e
[7080ebd]: https://github.com/skyleedevzero86/mini-office/commit/7080ebd
[00cf9cc]: https://github.com/skyleedevzero86/mini-office/commit/00cf9cc
[6083f3b]: https://github.com/skyleedevzero86/mini-office/commit/6083f3b
[5b30f86]: https://github.com/skyleedevzero86/mini-office/commit/5b30f86
[0ed63f1]: https://github.com/skyleedevzero86/mini-office/commit/0ed63f1
[c437747]: https://github.com/skyleedevzero86/mini-office/commit/c437747
[37b9510]: https://github.com/skyleedevzero86/mini-office/commit/37b9510
[6d0dfd7]: https://github.com/skyleedevzero86/mini-office/commit/6d0dfd7
[81a5675]: https://github.com/skyleedevzero86/mini-office/commit/81a5675
[d24511a]: https://github.com/skyleedevzero86/mini-office/commit/d24511a
[dd19b68]: https://github.com/skyleedevzero86/mini-office/commit/dd19b68
[02d7f80]: https://github.com/skyleedevzero86/mini-office/commit/02d7f80
[e264c3b]: https://github.com/skyleedevzero86/mini-office/commit/e264c3b
[f5db692]: https://github.com/skyleedevzero86/mini-office/commit/f5db692
[223e569]: https://github.com/skyleedevzero86/mini-office/commit/223e569
[2fce7f1]: https://github.com/skyleedevzero86/mini-office/commit/2fce7f1
[5a2b55f]: https://github.com/skyleedevzero86/mini-office/commit/5a2b55f
[5ac9787]: https://github.com/skyleedevzero86/mini-office/commit/5ac9787
[84515f2]: https://github.com/skyleedevzero86/mini-office/commit/84515f2
