-- =====================================================================================
-- Flyway 마이그레이션: 콘텐츠 메타 기본 테이블
-- 프로젝트: Content Meta Migration
-- 작성일: 2026-11-22
-- 설명: 작품과 시즌과 에피소드 테이블을 만든다
--       인물과 출연과 언어별 현지화와 지역별 공개 정보와 장르와 외부 표준 번호 연결 테이블도 만든다
--       구시스템 테이블은 건드리지 않고 옆에 테이블을 더한다
-- =====================================================================================

-- =====================================================================================
-- 1. 작품
-- 설명: 영화와 시리즈를 한 줄씩 담는다
--       원본 시스템과 원본 키 짝이 겹치지 않게 막아 같은 구시스템 행이 두 번 들어오지 않는다
-- =====================================================================================
CREATE TABLE content_title (
    title_id          BIGINT       NOT NULL AUTO_INCREMENT                COMMENT '작품 번호',
    title_type        VARCHAR(10)  NOT NULL                               COMMENT '작품 종류 영화 또는 시리즈',
    original_title    VARCHAR(300) NOT NULL                               COMMENT '원제',
    original_language VARCHAR(10)                                         COMMENT '원어 두 글자 언어 코드',
    release_date      DATE                                                COMMENT '영화 개봉일 또는 시리즈 첫 방영일',
    runtime_min       SMALLINT                                            COMMENT '상영 시간 분 단위',
    status            VARCHAR(10)  NOT NULL DEFAULT 'RELEASED'            COMMENT '공개 예정과 방영 중과 완결과 중단과 공개됨과 원본 삭제 가운데 하나인 상태',
    is_animation      TINYINT(1)   NOT NULL DEFAULT 0                     COMMENT '애니메이션이면 1',
    popularity        DECIMAL(10,3)                                       COMMENT '원본에서 받은 인기도',
    vote_average      DECIMAL(3,1)                                        COMMENT '10점 만점 평점',
    vote_count        INT                                                 COMMENT '평가 수',
    poster_path       VARCHAR(300)                                        COMMENT '포스터 경로',
    origin_system     VARCHAR(30)  NOT NULL                               COMMENT '구시스템 영화와 방송과 애니메이션과 직접 입력 가운데 하나인 원본 시스템',
    origin_key        VARCHAR(100) NOT NULL                               COMMENT '구시스템 순번 같은 원본 키',
    meta_version      INT          NOT NULL DEFAULT 1                     COMMENT '내용이 바뀔 때마다 1씩 오르는 판 번호',
    migration_run_id  BIGINT                                              COMMENT '마지막으로 반영한 이관 작업 번호',
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)  COMMENT '만든 때',
    updated_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '고친 때',
    PRIMARY KEY (title_id),
    CONSTRAINT uq_content_title_origin UNIQUE (origin_system, origin_key),
    CONSTRAINT ck_content_title_type CHECK (title_type IN ('MOVIE', 'SERIES')),
    CONSTRAINT ck_content_title_status CHECK (status IN ('PLANNED', 'RETURNING', 'ENDED', 'CANCELED', 'RELEASED', 'DELETED')),
    KEY ix_content_title_release (title_type, release_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='영화와 시리즈 작품';

-- =====================================================================================
-- 2. 시즌
-- 설명: 시리즈의 시즌을 담고 영화는 시즌을 두지 않는다
-- =====================================================================================
CREATE TABLE content_season (
    season_id      BIGINT       NOT NULL AUTO_INCREMENT                   COMMENT '시즌 번호',
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    season_no      SMALLINT     NOT NULL                                  COMMENT '시즌 차례 0은 특별편',
    season_name    VARCHAR(300)                                           COMMENT '시즌 이름',
    air_date       DATE                                                   COMMENT '시즌 첫 방영일',
    episode_count  SMALLINT                                               COMMENT '에피소드 수',
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)     COMMENT '만든 때',
    PRIMARY KEY (season_id),
    CONSTRAINT uq_content_season UNIQUE (title_id, season_no),
    CONSTRAINT fk_content_season_title FOREIGN KEY (title_id) REFERENCES content_title (title_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='시즌';

-- =====================================================================================
-- 3. 에피소드
-- 설명: 시즌의 회차를 담고 한 시즌 안에서 회차 번호가 겹치지 않게 막는다
-- =====================================================================================
CREATE TABLE content_episode (
    episode_id     BIGINT       NOT NULL AUTO_INCREMENT                   COMMENT '에피소드 번호',
    season_id      BIGINT       NOT NULL                                  COMMENT '시즌 번호',
    episode_no     SMALLINT     NOT NULL                                  COMMENT '회차 번호',
    episode_name   VARCHAR(300)                                           COMMENT '회차 제목',
    air_date       DATE                                                   COMMENT '방영일',
    runtime_min    SMALLINT                                               COMMENT '회차 길이 분 단위',
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)     COMMENT '만든 때',
    PRIMARY KEY (episode_id),
    CONSTRAINT uq_content_episode UNIQUE (season_id, episode_no),
    CONSTRAINT fk_content_episode_season FOREIGN KEY (season_id) REFERENCES content_season (season_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='에피소드';

-- =====================================================================================
-- 4. 인물
-- 설명: 배우와 감독 같은 사람을 담는다
--       구시스템에는 이름 글자만 있어 동명이인을 가를 수 없으니 이름만 있는 인물로 표시한다
--       외부 인물 번호가 붙으면 확인된 인물로 바꾼다
-- =====================================================================================
CREATE TABLE content_person (
    person_id      BIGINT       NOT NULL AUTO_INCREMENT                   COMMENT '인물 번호',
    person_name    VARCHAR(200) NOT NULL                                  COMMENT '표시 이름',
    original_name  VARCHAR(200)                                           COMMENT '원어 이름',
    name_only      TINYINT(1)   NOT NULL DEFAULT 1                        COMMENT '이름만으로 만든 인물이면 1 외부 번호로 확인되면 0',
    origin_system  VARCHAR(30)  NOT NULL                                  COMMENT '구시스템 이름과 TMDB와 직접 입력 가운데 하나인 원본 시스템',
    origin_key     VARCHAR(200) NOT NULL                                  COMMENT '구시스템은 이름 TMDB는 인물 번호인 원본 키',
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)     COMMENT '만든 때',
    PRIMARY KEY (person_id),
    CONSTRAINT uq_content_person_origin UNIQUE (origin_system, origin_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='인물';

-- =====================================================================================
-- 5. 출연진과 제작진
-- 설명: 작품과 인물을 잇고 역할과 배역 이름을 남긴다
-- =====================================================================================
CREATE TABLE content_credit (
    credit_id      BIGINT       NOT NULL AUTO_INCREMENT                   COMMENT '출연 번호',
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    person_id      BIGINT       NOT NULL                                  COMMENT '인물 번호',
    role_type      VARCHAR(10)  NOT NULL                                  COMMENT '출연과 감독과 각본과 기획 가운데 하나인 역할',
    character_name VARCHAR(200) NOT NULL DEFAULT ''                       COMMENT '배역 이름 없으면 빈 글자',
    credit_order   SMALLINT     NOT NULL DEFAULT 0                        COMMENT '표시 순서',
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)     COMMENT '만든 때',
    PRIMARY KEY (credit_id),
    CONSTRAINT uq_content_credit UNIQUE (title_id, person_id, role_type, character_name),
    CONSTRAINT ck_content_credit_role CHECK (role_type IN ('CAST', 'DIRECTOR', 'WRITER', 'CREATOR')),
    CONSTRAINT fk_content_credit_title FOREIGN KEY (title_id) REFERENCES content_title (title_id),
    CONSTRAINT fk_content_credit_person FOREIGN KEY (person_id) REFERENCES content_person (person_id),
    KEY ix_content_credit_person (person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='출연진과 제작진';

-- =====================================================================================
-- 6. 언어별 현지화
-- 설명: 작품의 제목과 줄거리를 언어마다 담고 언어 코드는 국제 표준 언어 태그를 쓴다
-- =====================================================================================
CREATE TABLE content_localization (
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    lang_code      VARCHAR(10)  NOT NULL                                  COMMENT '국제 표준 언어 태그',
    local_title    VARCHAR(300) NOT NULL                                  COMMENT '현지화 제목',
    overview       TEXT                                                   COMMENT '현지화 줄거리',
    source         VARCHAR(20)  NOT NULL                                  COMMENT '구시스템과 TMDB와 직접 입력과 기계 번역 가운데 하나인 출처',
    updated_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '고친 때',
    PRIMARY KEY (title_id, lang_code),
    CONSTRAINT fk_content_localization_title FOREIGN KEY (title_id) REFERENCES content_title (title_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='언어별 현지화';

-- =====================================================================================
-- 7. 지역별 공개 정보
-- 설명: 나라마다 다른 공개일과 관람 등급을 담고 지역 코드는 국제 표준 두 글자 나라 코드를 쓴다
-- =====================================================================================
CREATE TABLE content_title_region (
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    region_code    CHAR(2)      NOT NULL                                  COMMENT '두 글자 나라 코드',
    release_date   DATE                                                   COMMENT '그 지역 공개일',
    age_rating     VARCHAR(20)                                            COMMENT '그 지역 관람 등급 12와 15와 19와 전체',
    source         VARCHAR(20)  NOT NULL                                  COMMENT '구시스템과 TMDB와 KOBIS와 직접 입력 가운데 하나인 출처',
    PRIMARY KEY (title_id, region_code),
    CONSTRAINT fk_content_title_region_title FOREIGN KEY (title_id) REFERENCES content_title (title_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='지역별 공개 정보';

-- =====================================================================================
-- 8. 제작 국가
-- 설명: 작품을 만든 나라를 담고 공동 제작이면 나라마다 한 줄씩 둔다
-- =====================================================================================
CREATE TABLE content_title_country (
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    country_code   CHAR(2)      NOT NULL                                  COMMENT '제작 국가 두 글자 코드',
    PRIMARY KEY (title_id, country_code),
    CONSTRAINT fk_content_title_country_title FOREIGN KEY (title_id) REFERENCES content_title (title_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='제작 국가';

-- =====================================================================================
-- 9. 장르
-- 설명: 내부 장르 코드 하나에 TMDB 영화 장르 번호와 방송 장르 번호를 잇는다
--       TMDB는 영화와 방송의 장르 번호 체계가 달라서 두 칸을 따로 둔다
-- =====================================================================================
CREATE TABLE content_genre (
    genre_code     VARCHAR(20)  NOT NULL                                  COMMENT '내부 장르 코드',
    name_ko        VARCHAR(50)  NOT NULL                                  COMMENT '한국어 이름',
    name_en        VARCHAR(50)  NOT NULL                                  COMMENT '영어 이름',
    tmdb_movie_id  INT                                                    COMMENT 'TMDB 영화 장르 번호',
    tmdb_tv_id     INT                                                    COMMENT 'TMDB 방송 장르 번호',
    PRIMARY KEY (genre_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='장르';

-- =====================================================================================
-- 10. 작품별 장르
-- 설명: 작품 하나에 내부 장르 코드를 여러 개 붙인다
-- =====================================================================================
CREATE TABLE content_title_genre (
    title_id       BIGINT       NOT NULL                                  COMMENT '작품 번호',
    genre_code     VARCHAR(20)  NOT NULL                                  COMMENT '내부 장르 코드',
    PRIMARY KEY (title_id, genre_code),
    CONSTRAINT fk_content_title_genre_title FOREIGN KEY (title_id) REFERENCES content_title (title_id),
    CONSTRAINT fk_content_title_genre_genre FOREIGN KEY (genre_code) REFERENCES content_genre (genre_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='작품별 장르';

-- =====================================================================================
-- 11. 외부 표준 번호
-- 설명: 작품과 시즌과 에피소드와 인물을 TMDB와 IMDb와 KOBIS 번호에 잇는다
--       TMDB는 영화와 방송과 인물 번호가 따로 매겨져서 제공처를 셋으로 나눈다
--       같은 외부 번호가 두 대상에 붙지 않고 한 대상에 같은 제공처 번호가 둘 붙지 않게 막는다
-- =====================================================================================
CREATE TABLE content_external_id (
    external_id_seq BIGINT      NOT NULL AUTO_INCREMENT                   COMMENT '외부 번호 순번',
    entity_type    VARCHAR(10)  NOT NULL                                  COMMENT '작품과 시즌과 에피소드와 인물 가운데 하나인 대상 종류',
    entity_id      BIGINT       NOT NULL                                  COMMENT '대상 종류에 맞는 내부 번호',
    provider       VARCHAR(20)  NOT NULL                                  COMMENT 'TMDB 영화와 TMDB 방송과 TMDB 인물과 IMDb와 KOBIS 가운데 하나인 제공처',
    external_id    VARCHAR(50)  NOT NULL                                  COMMENT '제공처가 매긴 번호',
    match_method   VARCHAR(20)  NOT NULL                                  COMMENT '구시스템 값과 외부 호출 응답과 운영자 확인 가운데 하나인 연결 방법',
    verified       TINYINT(1)   NOT NULL DEFAULT 0                        COMMENT '운영자가 확인했으면 1',
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)     COMMENT '만든 때',
    updated_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '고친 때',
    PRIMARY KEY (external_id_seq),
    CONSTRAINT uq_external_id_value UNIQUE (provider, external_id),
    CONSTRAINT uq_external_id_owner UNIQUE (entity_type, entity_id, provider),
    CONSTRAINT ck_external_id_entity CHECK (entity_type IN ('TITLE', 'SEASON', 'EPISODE', 'PERSON')),
    CONSTRAINT ck_external_id_provider CHECK (provider IN ('TMDB_MOVIE', 'TMDB_TV', 'TMDB_PERSON', 'IMDB', 'KOBIS'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='외부 표준 번호 연결';
