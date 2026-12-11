<img width="1892" alt="AI 백오피스 구성도" src="docs/images/ai-backoffice-architecture.png" />

<br/>

# Content Meta Migration · AI 백오피스

## 프로젝트 소개

**Content Meta Migration**은 2022년 영화 서비스의 작품 자료를 새 구조로 옮기는 시스템입니다.<br/>
옮기는 동안 예전 서비스는 멈추지 않습니다.<br/>
새 구조는 TMDB와 IMDb와 KOBIS의 작품 정보 기준에 맞췄습니다.<br/>
옮긴 작품 정보는 운영자가 화면이나 AI 채팅으로 관리합니다.<br/>

- **자료 옮기기**: 예전 표는 그대로 두고 새 표로 옮깁니다.<br/>
  옮긴 뒤 건수와 내용이 같은지 맞춰 봅니다.
- **작품 정보**: 작품과 시즌과 회차를 관리합니다.<br/>
  인물과 언어별 제목과 줄거리도 함께 관리합니다.
- **TMDB 연동**: 포스터와 영어 제목과 예고편을 TMDB에서 가져옵니다.<br/>
  출연진과 제작진과 빠진 회차도 가져옵니다.
- **백오피스**: 로그인과 편성과 이슈와 공지사항 화면이 있습니다.<br/>
  승인함과 작업 기록 화면도 있습니다.
- **AI 채팅**: 말로 일을 시킵니다.<br/>
  AI는 시킨 사람의 권한 안에서만 일합니다.<br/>
  위험한 변경은 사람이 승인한 뒤에 실행합니다.
- **모니터링**: 정기 작업 기록과 품질 점검 결과를 차트로 봅니다.

---

## 용어 풀이

| 용어 | 뜻 |
| --- | --- |
| 예전 자료 | 2022년 영화 서비스가 쓰던 movies · MergedTVShow · cartoon_video 표 |
| 맞춰 보기 | 예전 자료와 옮긴 자료의 건수와 내용이 같은지 비교하는 일 |
| 저장 프로시저 | 데이터베이스 안에 넣어 둔 작업 순서 |
| TMDB | 영화와 드라마 정보를 모아 둔 외부 사이트 |
| 운영 열쇠 | 작품 정보를 바꿀 때 필요한 비밀 값 |
| gateway | 모든 요청이 처음 들어오는 서버 |
| 승인 | 위험한 변경을 다른 사람이 보고 허락하는 일 |

---

## 아키텍처

### 1. 전체 구성

```mermaid
graph TD
    Browser[운영자 화면]
    Gateway[gateway<br/>로그인 확인과 길 안내]
    Auth[auth<br/>로그인과 역할과 담당 채널]
    Operation[operation<br/>편성과 이슈와 공지]
    Governance[governance<br/>승인과 정책과 작업 기록]
    Agent[agent<br/>AI 채팅]
    Mcp[mcp-server<br/>AI가 쓸 수 있는 일만 엶]
    Meta[content-meta<br/>작품 정보와 자료 옮기기]
    DB[MySQL<br/>서비스마다 나눈 저장 공간]
    Tmdb[TMDB]
    Browser --> Gateway
    Gateway --> Auth
    Gateway --> Operation
    Gateway --> Governance
    Gateway --> Agent
    Gateway --> Meta
    Agent --> Mcp
    Mcp --> Governance
    Mcp --> Operation
    Mcp --> Meta
    Meta --> Tmdb
    Auth --> DB
    Operation --> DB
    Governance --> DB
    Meta --> DB
```

<img width="1892" alt="AWS 배포 계획" src="docs/images/aws-deploy-plan.png" />

서버 코드는 모든 서비스가 같은 네 겹으로 나뉩니다.<br/>

- **presentation**: 화면과 다른 서비스가 부르는 주소를 받습니다.
- **application**: 일의 순서와 데이터베이스에 쓰는 범위를 정합니다.
- **domain**: 작품과 승인과 편성의 규칙을 담습니다.
- **infrastructure**: 데이터베이스와 TMDB와 파일 저장소에 이어집니다.

서비스끼리는 REST로만 부릅니다.<br/>
다른 서비스의 표는 직접 읽거나 쓰지 않습니다.<br/>

### 2. 주요 기술 스택

- **content-meta**: Java 21 · Spring Boot 4.1.2 · MyBatis 4.1.0 · Flyway · MySQL 저장 프로시저
- **백오피스 서비스**: Kotlin 2.3 · Spring Boot 4.1.2 · Spring Cloud 2025.1 · Spring Data JPA
- **AI**: Spring AI 2.0 · MCP 2.0
- **저장소**: MySQL 8 · Redis · 로컬 파일은 MinIO · 운영 파일은 S3
- **화면**: React 19 · TypeScript 5.9 · Vite 7 · Refine 5 · Ant Design 5 · TanStack Query
- **테스트**: JUnit 5 · Mockito · Testcontainers MySQL
- **배포 계획**: Docker · AWS EKS · ECR · Argo CD · Secrets Manager · CloudWatch

---

## ERD

### 1. 작품 정보

```mermaid
erDiagram
    content_title ||--o{ content_season : "시즌"
    content_season ||--o{ content_episode : "회차"
    content_title ||--o{ content_localization : "언어별 제목"
    content_title ||--o{ content_title_genre : "장르"
    content_genre ||--o{ content_title_genre : "작품"
    content_title ||--o{ content_title_country : "제작 나라"
    content_title ||--o{ content_title_region : "지역별 공개"
    content_title ||--o{ content_credit : "예전 출연진"
    content_person ||--o{ content_credit : "출연"
    content_title ||--o{ content_tmdb_credit : "TMDB 출연진"
    content_person ||--o{ content_tmdb_credit : "출연"
    content_title ||--o{ content_external_id : "다른 사이트 번호"
    content_title ||--o{ content_tmdb_episode_credit : "회차별 TMDB 출연진"
    content_person ||--o{ content_tmdb_episode_credit : "회차 출연"
    content_title ||--o{ content_tmdb_relation : "비슷한 작품과 추천 작품"
    content_person ||--o{ content_person_match : "예전 인물"
    content_person ||--o{ content_person_match : "TMDB 인물"

    content_title {
        bigint title_id PK
        varchar title_type
        varchar original_title
        date release_date
        int runtime_min
        varchar status
        varchar poster_path
    }
    content_season {
        bigint season_id PK
        bigint title_id FK
        int season_no
        int episode_count
    }
    content_episode {
        bigint episode_id PK
        bigint season_id FK
        int episode_no
        date air_date
    }
    content_localization {
        bigint title_id FK
        varchar lang_code
        varchar local_title
        text overview
        varchar source
    }
    content_genre {
        varchar genre_code PK
        varchar name_ko
        int tmdb_movie_id
        int tmdb_tv_id
    }
    content_title_genre {
        bigint title_id FK
        varchar genre_code FK
    }
    content_title_country {
        bigint title_id FK
        varchar country_code
    }
    content_title_region {
        bigint title_id FK
        varchar region_code
        date release_date
        varchar age_rating
    }
    content_person {
        bigint person_id PK
        varchar person_name
        varchar original_name
        varchar origin_system
        varchar origin_key
    }
    content_credit {
        bigint credit_id PK
        bigint title_id FK
        bigint person_id FK
        varchar role_type
        varchar character_name
    }
    content_tmdb_credit {
        bigint credit_id PK
        bigint title_id FK
        bigint person_id FK
        varchar role_type
        varchar job
        varchar character_name
        int episode_count
    }
    content_external_id {
        bigint external_id_seq PK
        varchar entity_type
        bigint entity_id
        varchar provider
        varchar external_id
        varchar match_method
    }
    content_tmdb_episode_credit {
        bigint title_id PK
        int season_no PK
        int episode_no PK
        bigint person_id PK
        varchar credit_kind PK
        varchar character_name
        int credit_order
    }
    content_tmdb_relation {
        bigint title_id FK
        varchar relation_type
        varchar target_kind
        bigint target_tmdb_id
        varchar target_title
        int rank_no
    }
    content_person_match {
        bigint legacy_person_id FK
        bigint tmdb_person_id FK
        varchar decision
        varchar decided_by
    }
    content_person_work {
        bigint tmdb_person_id
        varchar role_type
        varchar media_kind
        bigint tmdb_id
        varchar work_title
        varchar note
    }
```

- 다른 사이트 번호는 작품과 시즌과 회차와 인물 어디에나 붙습니다.<br/>
  그래서 대상 종류와 대상 번호로 잇습니다.
- 영화는 TMDB_MOVIE로 저장합니다.<br/>
  시리즈는 TMDB_TV로 저장합니다.<br/>
  같은 숫자 번호가 섞이지 않습니다.
- 예전 출연진과 TMDB 출연진은 다른 표에 둡니다.<br/>
  예전 자료를 다시 옮겨도 TMDB 출연진은 지워지지 않습니다.
- content_person_work는 외래 키 없이 TMDB 인물 번호로만 이어집니다.

### 2. 자료 옮기기와 운영

```mermaid
erDiagram
    migration_run ||--o{ migration_issue : "문제"
    migration_run ||--o{ migration_verify : "맞춰 보기 결과"
    migration_run ||--o{ migration_work_key : "옮긴 원본 번호"
    legacy_change_log }o--|| migration_run : "반영한 작업"
    batch_job ||--o{ batch_job_run : "실행 기록"
    batch_job_run ||--o{ dq_result : "점검 결과"
    dq_rule ||--o{ dq_result : "규칙"

    migration_run {
        bigint run_id PK
        varchar mode
        varchar status
        int batch_size
        int error_count
    }
    migration_issue {
        bigint issue_id PK
        bigint run_id
        varchar source_table
        varchar issue_type
        varchar severity
    }
    migration_verify {
        bigint verify_id PK
        bigint run_id
        varchar source_table
        int missing_count
        int mismatch_count
        int orphan_count
    }
    migration_work_key {
        bigint run_id
        varchar source_table
        int source_seq
    }
    legacy_change_log {
        bigint change_id PK
        varchar source_table
        int source_seq
        varchar operation
        bigint applied_run_id
    }
    batch_job {
        varchar job_name PK
        int max_minutes
        tinyint enabled
    }
    batch_job_run {
        bigint job_run_id PK
        varchar job_name FK
        varchar status
        tinyint sla_breached
    }
    dq_rule {
        varchar rule_code PK
        varchar rule_name
        int threshold
    }
    dq_result {
        bigint job_run_id FK
        varchar rule_code FK
        int violation_count
        varchar result
    }
    operator_token {
        bigint token_id PK
        char token_hash
        varchar token_hint
        varchar holder_name
        datetime expires_at
        datetime last_used_at
        int use_count
        datetime revoked_at
    }
    work_log {
        bigint log_id PK
        varchar procedure_nm
        char operation
        varchar target_table
        varchar target_key
        varchar worker
        datetime work_dt
    }
    code_map {
        varchar code_group
        varchar legacy_code
        varchar new_code
    }
```

- 예전 표인 movies와 MergedTVShow와 cartoon_video는 모양을 바꾸지 않습니다.
- 예전 표가 바뀌면 legacy_change_log에 기록이 쌓입니다.<br/>
  바뀐 것만 옮기기가 이 기록을 읽어 새 표에 반영합니다.
- 운영자가 고친 내용은 work_log에 남습니다.
- 운영 열쇠는 operator_token에 남습니다.<br/>
  열쇠 원문은 저장하지 않습니다.
- 백오피스 서비스는 auth와 operation과 governance마다 저장 공간을 따로 씁니다.<br/>
  다른 서비스의 표와 엮어 읽지 않습니다.

---

## 주요 기능

- **자료 옮기기**: 처음 옮기기와 바뀐 것만 옮기기는 같은 저장 프로시저를 씁니다.<br/>
  같은 작업을 다시 돌려도 결과가 같습니다.
- **맞춰 보기와 전환**: 빠진 것과 다른 것과 새 쪽에만 있는 것을 셉니다.<br/>
  세 값이 모두 0일 때만 새 시스템으로 바꿀 수 있습니다.<br/>
  바꾸기 전에는 새 작품 목록이 열리지 않습니다.
- **원본 보호**: 원래 제목과 공개일과 상영 시간과 상태는 예전 자료를 따릅니다.<br/>
  TMDB에서 가져올 때도 이 값은 바꾸지 않습니다.
- **운영자 수정 보호**: 운영자가 고친 제목과 줄거리는 TMDB 값으로 덮지 않습니다.<br/>
  이미 이어 둔 다른 사이트 번호도 덮지 않습니다.
- **TMDB 가져오기**: 작품 후보를 찾아 잇습니다.<br/>
  포스터와 영어 제목과 줄거리를 가져옵니다.<br/>
  예고편은 한국어를 먼저 보여 줍니다.<br/>
  시즌과 회차와 출연진과 제작진도 가져옵니다.
- **출연진**: 사람은 TMDB 인물 번호로 가릅니다.<br/>
  이름만 같은 예전 인물과는 합치지 않습니다.<br/>
  한 사람이 맡은 배역과 일을 모두 남깁니다.
- **승인**: 승인과 반려는 AI에게 맡기지 않습니다.<br/>
  승인 직전에 권한과 충돌을 다시 봅니다.<br/>
  같은 승인은 한 번만 실행합니다.
- **편성**: 담당 채널 안에서만 초안을 만듭니다.<br/>
  시간이 겹치면 화면에 알립니다.<br/>
  게시는 승인 요청으로 올립니다.
- **회원과 권한**: 역할마다 보이는 메뉴와 버튼이 다릅니다.<br/>
  로그인하지 않으면 콘텐츠 보기 화면에 수정 버튼이 보이지 않습니다.
- **운영 열쇠**: 작품 정보를 바꾸는 주소는 운영 열쇠가 있어야 열립니다.<br/>
  서버에 열쇠가 비어 있으면 모든 요청을 거절합니다.
- **공지사항과 알림**: 공지를 위에 고정하고 파일을 붙입니다.<br/>
  메시지와 알림과 Discord 알림을 보냅니다.
- **화면**: 휴대폰과 태블릿과 컴퓨터 크기에 맞춰 바뀝니다.<br/>
  화면에는 쉬운 말만 씁니다.<br/>
  자세한 오류는 로그에만 남깁니다.

---

## 폴더 구조

```
content-meta-migration/
├── backend/
│   ├── src/                         content-meta 작품 정보와 자료 옮기기
│   │   ├── migration/               옮기기와 맞춰 보기와 시스템 전환
│   │   ├── operation/               정기 작업과 품질 점검
│   │   ├── catalog/                 작품 조회와 수정
│   │   ├── dashboard/               대시보드와 통계
│   │   ├── tmdb/                    TMDB 찾기와 잇기와 가져오기
│   │   └── resources/db/            예전 표와 새 표와 저장 프로시저
│   ├── aibo-framework/              서비스들이 함께 쓰는 코드
│   ├── aibo-gateway/                gateway
│   ├── aibo-module-auth/            로그인과 역할
│   ├── aibo-module-operation/       편성과 이슈와 공지
│   ├── aibo-module-governance/      승인과 정책과 작업 기록
│   ├── aibo-module-mcp/             AI가 쓸 수 있는 일
│   └── aibo-module-agent/           AI 채팅
├── frontend/src/
│   ├── pages/                       콘텐츠 보기 화면
│   └── backoffice/                  /bo 백오피스 화면
└── docker-compose.yml
```

---

## 장점 및 차별점

- **멈추지 않는 옮기기**: 옮기는 동안 예전 서비스는 그대로 돕니다.<br/>
  새 시스템은 맞춰 보기 결과가 모두 0일 때만 엽니다.
- **규칙은 데이터베이스 한 곳에**: 옮기기와 검증과 운영자 수정은 저장 프로시저가 맡습니다.<br/>
  서버는 저장 프로시저를 부르기만 합니다.
- **사람과 AI가 같은 규칙**: 화면에서 하든 채팅으로 하든 같은 권한 검사와 승인을 거칩니다.<br/>
  권한은 mcp-server와 업무 서비스에서 두 번 봅니다.
- **기록이 빠지지 않음**: 작업 기록은 각 서비스에 먼저 남깁니다.<br/>
  그다음 governance로 모읍니다.<br/>
  governance가 잠시 멈춰도 기록이 사라지지 않습니다.
- **실제 데이터베이스로 테스트**: 통합 테스트는 Testcontainers MySQL에서 돕니다.<br/>
  저장 프로시저까지 그대로 실행합니다.

---

## 실행 방법

```bash
# 데이터베이스 · 저장소 맨 위 폴더에서
docker compose up -d

# content-meta · 8086번
cd backend
./gradlew bootRun

# 백오피스 서비스
./gradlew :aibo-gateway:bootRun
./gradlew :aibo-module-auth:aibo-module-auth-server:bootRun
./gradlew :aibo-module-operation:aibo-module-operation-server:bootRun
./gradlew :aibo-module-governance:aibo-module-governance-server:bootRun
./gradlew :aibo-module-mcp:aibo-module-mcp-server:bootRun
./gradlew :aibo-module-agent:aibo-module-agent-server:bootRun

# frontend · 5173번
cd frontend
pnpm install
pnpm dev
```

Windows에서는 `./gradlew` 대신 `.\gradlew.bat`을 씁니다.<br/>
운영 열쇠는 `ADMIN_TOKEN` 환경 변수로 넣습니다.<br/>
TMDB 키는 `TMDB_API_KEY` 환경 변수로 넣습니다.<br/>
두 값은 저장소에 올리지 않습니다.<br/>

| 서비스 | 번호 |
| --- | --- |
| gateway | 8080 |
| auth | 8081 |
| operation | 8082 |
| governance | 8083 |
| agent | 8084 |
| mcp-server | 8085 |
| content-meta | 8086 |
| frontend | 5173 |
| MySQL | 3307 |

### 테스트

```bash
cd backend
./gradlew test

cd frontend
pnpm typecheck
pnpm lint
pnpm build
```

테스트를 돌리려면 Docker가 켜져 있어야 합니다.<br/>

---

## 성능 최적화

### 자료 옮기기

- 예전 자료는 정한 줄 수씩 나눠 옮깁니다.
- 나눈 묶음마다 저장을 확정합니다.
- 처음 옮기기와 바뀐 것만 옮기기는 같은 저장 프로시저를 씁니다.
- 예전 자료 25,000줄을 만들어 옮기는 테스트가 있습니다.
- 맞춰 보기는 빠짐과 다름과 새 쪽에만 있음 세 가지로 나눠 알립니다.

### TMDB 호출

- TMDB는 데이터베이스 작업 밖에서 부릅니다.
- 데이터베이스 작업은 저장할 때만 엽니다.
- 같은 TMDB 응답은 30분 동안 보관합니다.
- TMDB가 응답하지 않으면 데이터베이스는 바뀌지 않습니다.
- 출연진은 배우 200명과 전체 500줄까지 저장합니다.
- 그 밖의 제작진은 제작과 음악과 촬영과 편집과 캐스팅만 남깁니다.

### 데이터베이스

- 서비스마다 저장 공간을 나눕니다.
- 서로의 표를 엮어 읽지 않습니다.
- 출연진 표에는 인물로 찾는 색인과 작품으로 찾는 색인을 둡니다.
- 출연진을 다시 저장하면 그 작품의 출연진을 통째로 바꿉니다.
- 몇 번을 다시 저장해도 결과가 같습니다.

### AI 채팅

- 한 번의 대화에서 AI가 할 일을 부르는 횟수는 8번까지입니다.
- 위험한 일은 바로 하지 않고 승인 요청 번호만 답합니다.

---

## 문제 해결

### 일반적인 문제

1. **작품 목록이 열리지 않음**: content-meta를 다시 띄우면 예전 자료를 읽도록 돌아갑니다.<br/>
   맞춰 보기를 돌려 세 값이 모두 0인지 봅니다.<br/>
   그다음 새 시스템으로 바꿉니다.
2. **작품 정보 저장이 거절됨**: 운영 열쇠가 비어 있거나 다릅니다.<br/>
   서버의 `ADMIN_TOKEN` 값과 화면 설정의 운영 열쇠가 같은지 봅니다.
3. **TMDB 메뉴가 보이지 않음**: 서버에 `TMDB_API_KEY` 값이 없습니다.<br/>
   키를 넣고 content-meta를 다시 띄웁니다.
4. **연동 서비스 호출에 실패했습니다가 나옴**: 그 화면이 부르는 서비스가 꺼져 있습니다.<br/>
   자세한 주소와 추적 번호는 브라우저 콘솔과 서비스 로그에 남습니다.
5. **수정 버튼이 보이지 않음**: 백오피스에 로그인하지 않은 상태입니다.<br/>
   메뉴 아래 로그인 버튼으로 로그인합니다.

### 로그 확인

```bash
# 데이터베이스 로그
docker compose logs -f mysql

# 서비스 로그는 bootRun을 띄운 창에 나옵니다
```

---

## 지원

- **content-meta API 문서**: http://localhost:8086/swagger-ui.html
- **frontend 콘텐츠 보기**: http://localhost:5173
- **frontend 백오피스**: http://localhost:5173/bo
- **이슈**: GitHub Issues
