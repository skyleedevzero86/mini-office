package com.sleekydz86.contentmeta.tmdb.application;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public final class TmdbExploreViews {

    private TmdbExploreViews() {
    }

    @Schema(description = "TMDB 작품이나 인물 카드 한 장입니다.")
    public record Card(
            @Schema(description = "종류입니다. movie는 영화, tv는 시리즈, person은 인물입니다.", example = "tv") String kind,
            @Schema(description = "TMDB 번호입니다.", example = "1399") long tmdbId,
            @Schema(description = "제목이나 이름입니다.", example = "왕좌의 게임") String title,
            @Schema(description = "원래 제목입니다. 없으면 null입니다.", nullable = true) String originalTitle,
            @Schema(description = "공개일이나 첫 방송일입니다. 없으면 null입니다.", nullable = true) String date,
            @Schema(description = "포스터나 인물 사진 주소입니다. 없으면 null입니다.", nullable = true) String imageUrl,
            @Schema(description = "장면 사진 주소입니다. 없으면 null입니다.", nullable = true) String backdropUrl,
            @Schema(description = "TMDB 평점입니다. 없으면 null입니다.", nullable = true) Double voteAverage,
            @Schema(description = "줄거리입니다. 없으면 null입니다.", nullable = true) String overview,
            @Schema(description = "카드 아래에 붙는 짧은 설명입니다. 배역 이름이나 맡은 일입니다. 없으면 null입니다.", nullable = true) String note,
            @Schema(description = "이 TMDB 작품에 연결된 내부 작품 번호입니다. 연결된 작품이 없거나 인물이면 null입니다.", nullable = true) Long internalTitleId
    ) {
        public Card withInternalTitleId(Long titleId) {
            return new Card(kind, tmdbId, title, originalTitle, date, imageUrl, backdropUrl, voteAverage, overview, note, titleId);
        }
    }

    @Schema(description = "TMDB 목록 한 쪽입니다.")
    public record CardPage(
            @Schema(description = "지금 쪽 번호입니다. 1부터 셉니다.", example = "1") int page,
            @Schema(description = "전체 쪽 수입니다.", example = "500") int totalPages,
            @Schema(description = "카드 목록입니다.") List<Card> items
    ) {
    }

    @Schema(description = "출연자나 제작진 한 명입니다.")
    public record PersonCard(
            @Schema(description = "TMDB 인물 번호입니다.", example = "239019") long tmdbId,
            @Schema(description = "이름입니다.", example = "키트 해링턴") String name,
            @Schema(description = "사진 주소입니다. 없으면 null입니다.", nullable = true) String profileUrl,
            @Schema(description = "배역 이름이나 맡은 일입니다. 없으면 null입니다.", nullable = true) String role,
            @Schema(description = "시리즈에서 나온 회차 수입니다. 영화이거나 모르면 null입니다.", nullable = true) Integer episodeCount
    ) {
    }

    @Schema(description = "영상 한 편입니다.")
    public record Video(
            @Schema(description = "영상 제목입니다.") String name,
            @Schema(description = "YouTube 영상 키입니다.") String youtubeKey,
            @Schema(description = "영상 종류입니다. Trailer, Teaser, Clip, Featurette 같은 TMDB 값입니다.") String type,
            @Schema(description = "영상 언어 코드입니다. 없으면 null입니다.", nullable = true) String language
    ) {
    }

    @Schema(description = "볼 수 있는 곳 한 군데입니다.")
    public record Provider(
            @Schema(description = "서비스 이름입니다.", example = "Netflix") String name,
            @Schema(description = "로고 주소입니다. 없으면 null입니다.", nullable = true) String logoUrl,
            @Schema(description = "보는 방법입니다. 정액제, 대여, 구매, 무료, 광고 중 하나입니다.", example = "정액제") String method
    ) {
    }

    @Schema(description = "TMDB 사용자 리뷰 한 개입니다.")
    public record Review(
            @Schema(description = "쓴 사람입니다.") String author,
            @Schema(description = "리뷰 내용입니다.") String content,
            @Schema(description = "쓴 사람이 준 점수입니다. 없으면 null입니다.", nullable = true) Double rating,
            @Schema(description = "쓴 날짜입니다.") String createdAt,
            @Schema(description = "TMDB 리뷰 주소입니다. 없으면 null입니다.", nullable = true) String url
    ) {
    }

    @Schema(description = "시즌 한 개의 요약입니다.")
    public record SeasonSummary(
            @Schema(description = "시즌 번호입니다. 0은 특별편입니다.", example = "1") int seasonNo,
            @Schema(description = "시즌 이름입니다.") String name,
            @Schema(description = "첫 방송일입니다. 없으면 null입니다.", nullable = true) String airDate,
            @Schema(description = "회차 수입니다.", example = "10") int episodeCount,
            @Schema(description = "시즌 포스터 주소입니다. 없으면 null입니다.", nullable = true) String posterUrl
    ) {
    }

    @Schema(description = "TMDB 작품 상세입니다. 비슷한 작품, 추천 작품, 출연진, 영상, 볼 수 있는 곳, 리뷰를 한 번에 담습니다.")
    public record TitleDetail(
            @Schema(description = "종류입니다. movie는 영화, tv는 시리즈입니다.", example = "tv") String kind,
            @Schema(description = "TMDB 번호입니다.", example = "1399") long tmdbId,
            @Schema(description = "이 TMDB 작품에 연결된 내부 작품 번호입니다. 연결된 작품이 없으면 null입니다.", nullable = true) Long internalTitleId,
            @Schema(description = "제목입니다.") String title,
            @Schema(description = "원래 제목입니다.", nullable = true) String originalTitle,
            @Schema(description = "한 줄 소개입니다. 없으면 null입니다.", nullable = true) String tagline,
            @Schema(description = "줄거리입니다. 한국어가 없으면 영어입니다. 둘 다 없으면 null입니다.", nullable = true) String overview,
            @Schema(description = "포스터 주소입니다.", nullable = true) String posterUrl,
            @Schema(description = "장면 사진 주소입니다.", nullable = true) String backdropUrl,
            @Schema(description = "공개일이나 첫 방송일입니다.", nullable = true) String date,
            @Schema(description = "상영 시간이나 한 회 길이입니다. 분 단위입니다.", nullable = true) Integer runtime,
            @Schema(description = "TMDB 상태 값입니다.", nullable = true) String status,
            @Schema(description = "한국 관람 등급입니다. 없으면 null입니다.", nullable = true) String certification,
            @Schema(description = "TMDB 평점입니다.", nullable = true) Double voteAverage,
            @Schema(description = "TMDB 평가 수입니다.", nullable = true) Integer voteCount,
            @Schema(description = "장르 이름 목록입니다.") List<String> genres,
            @Schema(description = "제작 국가 이름 목록입니다.") List<String> countries,
            @Schema(description = "방송사나 제작사 이름 목록입니다.") List<String> companies,
            @Schema(description = "감독이나 시리즈를 만든 사람 목록입니다.") List<PersonCard> makers,
            @Schema(description = "출연진 목록입니다. 앞에서 30명까지입니다.") List<PersonCard> cast,
            @Schema(description = "영상 목록입니다. 예고편이 앞에 옵니다.") List<Video> videos,
            @Schema(description = "시즌 목록입니다. 영화면 빈 목록입니다.") List<SeasonSummary> seasons,
            @Schema(description = "TMDB가 고른 비슷한 작품입니다.") List<Card> similar,
            @Schema(description = "이 작품을 본 사람에게 TMDB가 추천하는 작품입니다.") List<Card> recommendations,
            @Schema(description = "같은 시리즈 영화 묶음입니다. 영화가 묶음에 들어 있지 않으면 빈 목록입니다.") List<Card> collection,
            @Schema(description = "영화 묶음 이름입니다. 없으면 null입니다.", nullable = true) String collectionName,
            @Schema(description = "키워드 목록입니다.") List<String> keywords,
            @Schema(description = "한국에서 볼 수 있는 곳 목록입니다.") List<Provider> providers,
            @Schema(description = "볼 수 있는 곳 안내 주소입니다. 없으면 null입니다.", nullable = true) String providerLink,
            @Schema(description = "TMDB 사용자 리뷰입니다. 앞에서 5개까지입니다.") List<Review> reviews,
            @Schema(description = "공식 홈페이지 주소입니다.", nullable = true) String homepage,
            @Schema(description = "TMDB 작품 주소입니다.") String tmdbUrl
    ) {
    }

    @Schema(description = "회차 한 개입니다.")
    public record Episode(
            @Schema(description = "회차 번호입니다.", example = "1") int episodeNo,
            @Schema(description = "회차 제목입니다.") String name,
            @Schema(description = "회차 줄거리입니다. 없으면 null입니다.", nullable = true) String overview,
            @Schema(description = "방송일입니다.", nullable = true) String airDate,
            @Schema(description = "길이입니다. 분 단위입니다.", nullable = true) Integer runtime,
            @Schema(description = "회차 장면 사진 주소입니다.", nullable = true) String stillUrl,
            @Schema(description = "TMDB 평점입니다.", nullable = true) Double voteAverage
    ) {
    }

    @Schema(description = "시즌 한 개의 회차 목록입니다.")
    public record SeasonDetail(
            @Schema(description = "시즌 번호입니다.", example = "1") int seasonNo,
            @Schema(description = "시즌 이름입니다.") String name,
            @Schema(description = "시즌 소개입니다.", nullable = true) String overview,
            @Schema(description = "회차 목록입니다.") List<Episode> episodes
    ) {
    }

    @Schema(description = "TMDB 인물 상세입니다.")
    public record PersonDetail(
            @Schema(description = "TMDB 인물 번호입니다.", example = "1253360") long tmdbId,
            @Schema(description = "이름입니다.") String name,
            @Schema(description = "주로 하는 일입니다. 배우, 감독, 각본 같은 값입니다.", nullable = true) String knownFor,
            @Schema(description = "소개 글입니다. 한국어가 없으면 영어입니다.", nullable = true) String biography,
            @Schema(description = "생일입니다.", nullable = true) String birthday,
            @Schema(description = "세상을 떠난 날입니다. 살아 있으면 null입니다.", nullable = true) String deathday,
            @Schema(description = "태어난 곳입니다.", nullable = true) String birthPlace,
            @Schema(description = "사진 주소입니다.", nullable = true) String profileUrl,
            @Schema(description = "다른 이름 목록입니다.") List<String> otherNames,
            @Schema(description = "출연작입니다. 최근 작품이 앞에 옵니다. 토크쇼와 뉴스와 리얼리티는 뺍니다.") List<Card> castWorks,
            @Schema(description = "감독이나 각본처럼 제작에 참여한 작품입니다.") List<Card> crewWorks,
            @Schema(description = "사진 주소 목록입니다.") List<String> photos,
            @Schema(description = "IMDb 인물 번호입니다.", nullable = true) String imdbId,
            @Schema(description = "인스타그램 계정입니다.", nullable = true) String instagram,
            @Schema(description = "TMDB 인물 주소입니다.") String tmdbUrl
    ) {
    }

    @Schema(description = "함께 출연한 배우 한 명입니다.")
    public record CoStar(
            @Schema(description = "TMDB 인물 번호입니다.") long tmdbId,
            @Schema(description = "이름입니다.") String name,
            @Schema(description = "사진 주소입니다.", nullable = true) String profileUrl,
            @Schema(description = "함께 나온 작품 수입니다.", example = "2") int sharedCount,
            @Schema(description = "함께 나온 작품 제목 목록입니다.") List<String> sharedTitles
    ) {
    }

    @Schema(description = "함께 작업한 사람들입니다. 대표작 8편의 출연진과 감독에서 모읍니다.")
    public record CoWorkers(
            @Schema(description = "함께 출연한 배우입니다. 함께 나온 작품이 많은 순서이고 24명까지입니다.") List<CoStar> actors,
            @Schema(description = "함께 작업한 감독입니다. 함께한 작품이 많은 순서이고 12명까지입니다.") List<CoStar> directors
    ) {
    }

    @Schema(description = "회차 한 개의 상세입니다. 회차 영상, 줄거리, 출연진, 연출과 극본을 담습니다.")
    public record EpisodeDetail(
            @Schema(description = "시즌 번호입니다.", example = "1") int seasonNo,
            @Schema(description = "회차 번호입니다.", example = "1") int episodeNo,
            @Schema(description = "회차 제목입니다.") String name,
            @Schema(description = "회차 줄거리입니다. 한국어가 없으면 영어입니다. 둘 다 없으면 null입니다.", nullable = true) String overview,
            @Schema(description = "방송일입니다.", nullable = true) String airDate,
            @Schema(description = "길이입니다. 분 단위입니다.", nullable = true) Integer runtime,
            @Schema(description = "회차 장면 사진 주소입니다.", nullable = true) String stillUrl,
            @Schema(description = "TMDB 평점입니다.", nullable = true) Double voteAverage,
            @Schema(description = "회차 영상입니다. 예고편이 앞에 옵니다. 없으면 빈 목록입니다.") List<Video> videos,
            @Schema(description = "이 회차 출연진입니다. 고정 출연이 먼저 오고 특별 출연이 뒤에 옵니다.") List<PersonCard> cast,
            @Schema(description = "이 회차 연출과 극본입니다.") List<PersonCard> crew,
            @Schema(description = "회차 장면 사진 주소 목록입니다.") List<String> stills
    ) {
    }
}
