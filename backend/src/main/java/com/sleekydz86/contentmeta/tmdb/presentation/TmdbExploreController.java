package com.sleekydz86.contentmeta.tmdb.presentation;

import com.sleekydz86.contentmeta.global.error.ApiError;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "TMDB 둘러보기", description = "TMDB 인기 목록, 검색, 작품 상세, 시즌 회차, 인물 상세, 함께 작업한 사람을 보여 주는 읽기 전용 주소입니다. 운영 토큰 없이 부를 수 있고 데이터베이스에 쓰지 않습니다. TMDB 응답은 서버 안에 정해진 시간 동안 보관합니다.")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT 목록 이름이나 작품 종류가 맞지 않으면 납니다.",
                content = @Content(schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "502", description = "D003 TMDB_UNAVAILABLE TMDB가 답하지 않거나 없는 번호이면 납니다.",
                content = @Content(schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "503", description = "D001 TMDB_NOT_CONFIGURED TMDB 키가 없으면 납니다.",
                content = @Content(schema = @Schema(implementation = ApiError.class)))
})
@RestController
public class TmdbExploreController {

    private final TmdbExploreService exploreService;

    public TmdbExploreController(TmdbExploreService exploreService) {
        this.exploreService = exploreService;
    }

    @Operation(summary = "TMDB 목록 보기", description = "이번 주 인기, 인기 영화, 인기 시리즈, 상영 중, 개봉 예정, 평점 높은 영화, 평점 높은 시리즈, 방송 중, 스포츠, 한국 뉴스 목록을 한 쪽씩 돌려줍니다.")
    @GetMapping("/api/catalog/tmdb/lists/{name}")
    public TmdbExploreViews.CardPage list(
            @Parameter(description = "목록 이름입니다.", example = "trending",
                    schema = @Schema(allowableValues = {"trending", "popular-movie", "popular-tv", "now-playing", "upcoming", "top-movie", "top-tv", "on-air", "sports", "news"}))
            @PathVariable String name,
            @Parameter(description = "쪽 번호입니다. 1부터 셉니다.", example = "1")
            @RequestParam(defaultValue = "1") int page) {
        return exploreService.list(name, page);
    }

    @Operation(summary = "TMDB 통합 검색", description = "영화, 시리즈, 인물을 한 번에 찾습니다.")
    @GetMapping("/api/catalog/tmdb/search")
    public TmdbExploreViews.CardPage search(
            @Parameter(description = "찾을 말입니다.", example = "손석구", required = true) @RequestParam String query,
            @Parameter(description = "쪽 번호입니다. 1부터 셉니다.", example = "1") @RequestParam(defaultValue = "1") int page) {
        return exploreService.search(query, page);
    }

    @Operation(summary = "TMDB 작품 상세", description = "작품 정보와 출연진, 영상, 시즌, 비슷한 작품, 추천 작품, 영화 묶음, 키워드, 한국에서 볼 수 있는 곳, 리뷰를 한 번에 돌려줍니다.")
    @GetMapping("/api/catalog/tmdb/titles/{kind}/{tmdbId}")
    public TmdbExploreViews.TitleDetail title(
            @Parameter(description = "작품 종류입니다.", example = "tv", schema = @Schema(allowableValues = {"movie", "tv"})) @PathVariable String kind,
            @Parameter(description = "TMDB 작품 번호입니다.", example = "1399") @PathVariable long tmdbId) {
        return exploreService.title(kind, tmdbId);
    }

    @Operation(summary = "TMDB 시즌 회차", description = "시리즈 한 시즌의 회차 제목, 줄거리, 방송일, 길이, 장면 사진을 돌려줍니다.")
    @GetMapping("/api/catalog/tmdb/titles/tv/{tmdbId}/seasons/{seasonNo}")
    public TmdbExploreViews.SeasonDetail season(
            @Parameter(description = "TMDB 시리즈 번호입니다.", example = "1399") @PathVariable long tmdbId,
            @Parameter(description = "시즌 번호입니다.", example = "1") @PathVariable int seasonNo) {
        return exploreService.season(tmdbId, seasonNo);
    }

    @Operation(summary = "TMDB 회차 상세", description = "시리즈 회차 하나의 영상, 줄거리, 출연진, 특별 출연, 연출과 극본, 장면 사진을 돌려줍니다. 회차 영상이 없는 작품이 많아 영상은 빈 목록일 수 있습니다.")
    @GetMapping("/api/catalog/tmdb/titles/tv/{tmdbId}/seasons/{seasonNo}/episodes/{episodeNo}")
    public TmdbExploreViews.EpisodeDetail episode(
            @Parameter(description = "TMDB 시리즈 번호입니다.", example = "1399") @PathVariable long tmdbId,
            @Parameter(description = "시즌 번호입니다.", example = "1") @PathVariable int seasonNo,
            @Parameter(description = "회차 번호입니다.", example = "1") @PathVariable int episodeNo) {
        return exploreService.episode(tmdbId, seasonNo, episodeNo);
    }

    @Operation(summary = "TMDB 인물 상세", description = "인물 소개와 출연작, 제작 참여작, 사진을 돌려줍니다.")
    @GetMapping("/api/catalog/tmdb/people/{tmdbId}")
    public TmdbExploreViews.PersonDetail person(
            @Parameter(description = "TMDB 인물 번호입니다.", example = "1253360") @PathVariable long tmdbId) {
        return exploreService.person(tmdbId);
    }

    @Operation(summary = "함께 작업한 사람", description = "인물의 대표작 8편에서 함께 출연한 배우와 함께 작업한 감독을 모아 함께한 작품이 많은 순서로 돌려줍니다. TMDB를 여러 번 부르므로 처음에는 몇 초 걸릴 수 있습니다.")
    @GetMapping("/api/catalog/tmdb/people/{tmdbId}/co-workers")
    public TmdbExploreViews.CoWorkers coWorkers(
            @Parameter(description = "TMDB 인물 번호입니다.", example = "1253360") @PathVariable long tmdbId) {
        return exploreService.coWorkers(tmdbId);
    }
}
