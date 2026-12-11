-- =====================================================================================
-- Flyway 마이그레이션: 구시스템 테이블
-- 프로젝트: Content Meta Migration
-- 작성일: 2026-11-22
-- 설명: 2022년 영화 메타 서비스의 테이블을 옛 코드에 남은 칸 이름대로 되살린다
--       날짜와 상영 시간은 글자로 들어 있고 배우와 감독과 나라는 한 칸에 쉼표로 이어져 있다
--       외부 표준 번호가 거의 없는 옛 구조를 바꾸지 않고 다시 만든다
--       실제 구시스템 데이터베이스에 붙일 때는 구시스템 테이블이 이미 있으니 구시스템 폴더를 빼고 첫 버전부터 적용한다
-- =====================================================================================

-- =====================================================================================
-- 1. 영화
-- 설명: KOBIS 박스오피스와 관리자 등록으로 들어온 영화를 담는다
-- =====================================================================================
CREATE TABLE IF NOT EXISTS movies (
    movie_seq       INT AUTO_INCREMENT PRIMARY KEY,
    movie_title     VARCHAR(200),
    movie_content   TEXT,
    movie_img       VARCHAR(300),
    movie_type      VARCHAR(100),
    movie_open_date VARCHAR(20),
    movie_rating    DECIMAL(4,1),
    movie_runtime   VARCHAR(20),
    movie_actor     VARCHAR(1000),
    movie_country   VARCHAR(100),
    admin_id        VARCHAR(50),
    movie_director  VARCHAR(200),
    movie_cnt       INT DEFAULT 0,
    movie_age       VARCHAR(20)
) DEFAULT CHARSET=utf8mb4;

-- =====================================================================================
-- 2. 방송 시리즈
-- 설명: TMDB 응답을 받은 모양대로 담는다
--       시리즈 번호 칸에 TMDB 방송 작품 번호를 담는다
-- =====================================================================================
CREATE TABLE IF NOT EXISTS MergedTVShow (
    mgSeq            INT AUTO_INCREMENT PRIMARY KEY,
    tvNumber         VARCHAR(20),
    tvName           VARCHAR(200),
    overview         TEXT,
    first_air_date   VARCHAR(20),
    popularity       DECIMAL(10,3),
    vote_average     DECIMAL(4,1),
    vote_count       INT,
    poster_path      VARCHAR(300),
    genreIds         VARCHAR(100),
    originCountry    VARCHAR(50),
    originalLanguage VARCHAR(10),
    originalName     VARCHAR(200),
    tvStatus         VARCHAR(10)
) DEFAULT CHARSET=utf8mb4;

-- =====================================================================================
-- 3. 애니메이션
-- 설명: 시작 화수와 끝 화수를 글자로 담는다
-- =====================================================================================
CREATE TABLE IF NOT EXISTS cartoon_video (
    ctSeq             INT AUTO_INCREMENT PRIMARY KEY,
    cartoonTitle      VARCHAR(200),
    englishTitle      VARCHAR(200),
    episode_start     VARCHAR(10),
    episode_end       VARCHAR(10),
    status            VARCHAR(10),
    airing_date       VARCHAR(20),
    category1         VARCHAR(100),
    productionCompany VARCHAR(200),
    genre             VARCHAR(100),
    synopsis          TEXT,
    posterPath        VARCHAR(300),
    voteAverage       VARCHAR(10)
) DEFAULT CHARSET=utf8mb4;
