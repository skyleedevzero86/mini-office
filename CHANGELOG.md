# Changelog

## 0.2.0 · 2026-12-12

0.1.0 뒤에 chor/dev에 쌓인 TMDB 확장과 백오피스 화면과 SQL 정리를 master에 합칩니다.

### Features

* **content-meta:** 대시보드와 모니터링과 데이터 이관 화면 조회는 로그인 없이 보이게 함 [27e3b3c]
* **frontend:** 작품 상세에 대표 장면과 시즌 카드와 비슷한 작품 영역을 넣고 예고편을 4초마다 넘김 [27e3b3c]
* **content-meta:** TMDB 출연진을 한꺼번에 모으는 작업과 인물 사진 저장 [2956b4c]
* **content-meta:** 함께 출연한 배우와 출연 횟수 조회 [2956b4c]
* **content-meta:** TMDB 호출이 제한이나 서버 오류나 시간 초과로 실패하면 세 번까지 다시 부름 [2956b4c]
* **content-meta:** TMDB 비슷한 작품과 추천 작품 저장 [c233cb9]
* **content-meta:** 우리에게 없는 작품을 새 콘텐츠 등록 후보로 보여 줌 [c233cb9]
* **content-meta:** 이름만으로 만든 예전 인물과 TMDB 인물을 사람이 보고 같은 사람인지 정하는 검토 [6ca0de8]
* **content-meta:** TMDB 반영 전에 바뀔 값을 미리 보고 고른 항목만 반영 [bbb8365]
* **content-meta:** TMDB 반영 되돌리기와 운영자가 고친 값 지키기 [bbb8365]
* **content-meta:** 인물 소개와 생일과 출연작과 IMDb 인물 번호 저장 [bbb8365]
* **content-meta:** 같은 작품이 두 번 들어간 후보 조회 [bbb8365]
* **mcp:** TMDB 비교와 함께 출연한 배우와 배우 출연작과 중복 작품 조회 툴 [bbb8365]
* **content-meta:** TMDB 회차별 출연진 저장과 한꺼번에 모으기 [6e41917]
* **frontend:** 백오피스 콘텐츠 메뉴에 모니터링 화면을 넣고 조회와 실행 권한을 나눔 [6e41917]
* **mcp:** 현지화 바꾸기 초안을 만들고 승인 뒤 반영하며 되돌리기 [6e41917]
* **frontend:** 콘텐츠 메뉴를 데이터 통합과 작품과 인물과 콘텐츠 관계 네 묶음으로 나눔 [6e41917]
* **frontend:** 중복일 수 있는 작품과 등록 후보 작품 화면 [6e41917]
* **frontend:** TMDB 출처 표시 [6e41917]
* **governance:** 현지화 수정 툴도 승인을 받아야 실행되게 하고 바꾸는 이유를 받음 [cf0b8d7]

### Bug Fixes

* CI에 설정 파일이 없어도 content-meta 테스트가 돌도록 테스트 설정을 코드에 넣음 [c37fd0a] [b23cf64]
* **gateway:** 승인을 거치지 않는 작품 정보 직접 수정 요청 막기 [bbb8365]
* **frontend:** 표 머리글과 키보드 조작과 위치 테두리와 글자 명도 대비 고침 [bbb8365] [6e41917]
* **frontend:** 인물 화면 공동 출연 제목을 같은 시즌과 회차 기준으로 고침 [cf0b8d7]
* **mcp:** 통합 테스트 툴 정책에 현지화 초안 툴이 빠져 CI 통합 테스트가 실패하던 문제 [0dd6bfa]

### Code Refactoring

* SQL 파일 54개 이름을 하는 일이 보이게 바꾸고 주석을 쉬운 한국어로 다시 씀 [cf0b8d7]

### Tests

* TMDB 출연진과 동명이인과 장애 때 기존 값 지키기 테스트 [2956b4c]
* 작품 관계 저장과 등록 후보 조회 테스트 [c233cb9]
* 인물 검토 통합 테스트 [6ca0de8]
* 회차별 출연진 저장과 모으기 통합 테스트 [6e41917]
* content-meta 테스트 9개 파일에 given when then 구분 [d623590]

### Documentation

* GitHub 이슈 양식 세 가지와 SECURITY.md [d623590]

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
[c37fd0a]: https://github.com/skyleedevzero86/mini-office/commit/c37fd0a
[b23cf64]: https://github.com/skyleedevzero86/mini-office/commit/b23cf64
[27e3b3c]: https://github.com/skyleedevzero86/mini-office/commit/27e3b3c
[2956b4c]: https://github.com/skyleedevzero86/mini-office/commit/2956b4c
[c233cb9]: https://github.com/skyleedevzero86/mini-office/commit/c233cb9
[6ca0de8]: https://github.com/skyleedevzero86/mini-office/commit/6ca0de8
[bbb8365]: https://github.com/skyleedevzero86/mini-office/commit/bbb8365
[6e41917]: https://github.com/skyleedevzero86/mini-office/commit/6e41917
[d623590]: https://github.com/skyleedevzero86/mini-office/commit/d623590
[cf0b8d7]: https://github.com/skyleedevzero86/mini-office/commit/cf0b8d7
[0dd6bfa]: https://github.com/skyleedevzero86/mini-office/commit/0dd6bfa
