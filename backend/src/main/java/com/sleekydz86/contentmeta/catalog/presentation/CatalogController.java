package com.sleekydz86.contentmeta.catalog.presentation;

import com.sleekydz86.contentmeta.catalog.application.CatalogQueryService;
import com.sleekydz86.contentmeta.catalog.application.TitleDetail;
import com.sleekydz86.contentmeta.catalog.application.TitleListItem;
import com.sleekydz86.contentmeta.catalog.application.TitleSort;
import com.sleekydz86.contentmeta.catalog.infrastructure.CoStarRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.EpisodeCoStarRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.GenreRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.TitleSummaryRow;
import com.sleekydz86.contentmeta.global.error.ApiError;
import com.sleekydz86.contentmeta.global.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "작품 읽기", description = "새 작품 메타에서 작품 목록, 쪽 나눈 목록, 장르, 작품 상세를 읽는 주소입니다. 운영 토큰 없이 누구나 부를 수 있습니다. 읽기 원천이 LEGACY인 동안에는 장르 목록을 빼고 모두 M005 오류로 닫혀 있고, 최근 대조 결과가 누락 0건, 불일치 0건, 고아 0건이 되어 운영자가 읽기 원천을 NEW로 바꾼 뒤에 열립니다.")
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogQueryService catalogQueryService;

    public CatalogController(CatalogQueryService catalogQueryService) {
        this.catalogQueryService = catalogQueryService;
    }

    @Operation(
            summary = "작품 간단 검색",
            description = "원제나 현지화 제목에 검색어가 들어간 작품을 간단한 형태로 돌려줍니다. 자동 완성이나 작품 고르기 화면에서 씁니다. "
                    + "운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절합니다. "
                    + "원본에서 삭제된 상태 DELETED 작품은 빠집니다. 정렬은 공개일이 늦은 순서, 같으면 작품 ID가 큰 순서로 고정입니다. "
                    + "표시 제목은 lang 언어의 현지화 제목이고, 그 언어 현지화가 없으면 원제를 씁니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "검색한 작품 목록입니다. 맞는 작품이 없으면 빈 목록입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT limit에 숫자가 아닌 값을 넣으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/titles")
    public List<TitleSummaryRow> search(
            @Parameter(description = "원제나 현지화 제목 안에 들어간 글자로 찾습니다. 비우거나 빈칸만 넣으면 검색어 없이 전체에서 고릅니다.", example = "유체이탈자")
            @RequestParam(required = false) String query,
            @Parameter(description = "표시 제목에 쓸 현지화 언어 코드입니다. ko, en, zh-TW 같은 형식이고 기본값은 ko입니다.", example = "ko")
            @RequestParam(defaultValue = "ko") String lang,
            @Parameter(description = "작품 유형입니다. MOVIE는 영화, SERIES는 시리즈입니다. 대소문자는 가리지 않고, 비우면 둘 다 찾습니다.",
                    example = "MOVIE", schema = @Schema(allowableValues = {"MOVIE", "SERIES"}))
            @RequestParam(required = false) String type,
            @Parameter(description = "돌려받을 최대 개수입니다. 기본값은 20, 최소 1, 최대 100이고 범위를 넘으면 가장 가까운 끝값으로 맞춥니다.", example = "20")
            @RequestParam(defaultValue = "20") int limit) {
        return catalogQueryService.search(query, lang, type, limit);
    }

    @Operation(
            summary = "작품 목록 쪽 나눠 보기",
            description = "조건에 맞는 작품을 쪽으로 나눠 돌려줍니다. 작품 목록 화면에서 씁니다. "
                    + "운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절합니다. "
                    + "원본에서 삭제된 상태 DELETED 작품은 언제나 빠집니다. 쪽 번호 page는 0부터 시작하고, 쪽 크기 size는 1부터 100 사이로 맞춥니다. "
                    + "정렬 sort는 RELEASE_DESC 공개일 늦은 순서, RELEASE_ASC 공개일 이른 순서로 공개일 없는 작품은 맨 뒤, TITLE_ASC 표시 제목 가나다 순서, "
                    + "RATING_DESC 평점 높은 순서로 평점 없는 작품은 맨 뒤, UPDATED_DESC 최근 수정 순서 다섯 가지이고 기본값은 RELEASE_DESC입니다. "
                    + "같은 값이면 작품 ID로 한 번 더 정렬합니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "쪽 나눈 작품 목록입니다. items에 그 쪽 작품, total에 전체 개수, totalPages에 전체 쪽 수가 옵니다. 맞는 작품이 없으면 items는 빈 목록이고 total과 totalPages는 0입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT page가 0보다 작거나, sort가 다섯 값 중 하나가 아니거나, page, size, animation 형식이 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/titles/page")
    public PageResponse<TitleListItem> page(
            @Parameter(description = "원제나 현지화 제목 안에 들어간 글자로 찾습니다. 비우거나 빈칸만 넣으면 조건에서 뺍니다.", example = "유체이탈자")
            @RequestParam(required = false) String query,
            @Parameter(description = "표시 제목에 쓸 현지화 언어 코드입니다. 기본값은 ko입니다. 그 언어 현지화가 없으면 원제를 보여 줍니다.", example = "ko")
            @RequestParam(defaultValue = "ko") String lang,
            @Parameter(description = "작품 유형입니다. MOVIE는 영화, SERIES는 시리즈입니다. 대소문자는 가리지 않고, 비우면 둘 다 찾습니다.",
                    example = "MOVIE", schema = @Schema(allowableValues = {"MOVIE", "SERIES"}))
            @RequestParam(required = false) String type,
            @Parameter(description = "내부 장르 코드입니다. 장르 목록 주소의 genreCode 값을 씁니다. 대소문자는 가리지 않고, 비우면 조건에서 뺍니다.",
                    example = "ACTION", schema = @Schema(allowableValues = {"ACTION", "ADVENTURE", "ANIMATION", "COMEDY", "CRIME", "DOCUMENTARY", "DRAMA", "FAMILY", "FANTASY", "HISTORY", "HORROR", "MUSIC", "MYSTERY", "ROMANCE", "SF", "THRILLER", "WAR", "WESTERN", "KIDS", "REALITY"}))
            @RequestParam(required = false) String genre,
            @Parameter(description = "작품 상태입니다. PLANNED 공개 예정, RETURNING 방영 중, ENDED 완결, CANCELED 중단, RELEASED 공개됨 가운데 하나입니다. 대소문자는 가리지 않고, 비우면 조건에서 뺍니다. DELETED 작품은 언제나 빠지므로 DELETED를 넣으면 빈 목록이 옵니다.",
                    example = "RELEASED", schema = @Schema(allowableValues = {"PLANNED", "RETURNING", "ENDED", "CANCELED", "RELEASED"}))
            @RequestParam(required = false) String status,
            @Parameter(description = "애니메이션 여부입니다. true는 애니메이션만, false는 애니메이션이 아닌 작품만 찾고, 비우면 조건에서 뺍니다.", example = "false")
            @RequestParam(required = false) Boolean animation,
            @Parameter(description = "정렬 기준입니다. RELEASE_DESC, RELEASE_ASC, TITLE_ASC, RATING_DESC, UPDATED_DESC 가운데 하나이고 기본값은 RELEASE_DESC입니다. 대문자로 정확히 넣어야 합니다.", example = "RELEASE_DESC")
            @RequestParam(defaultValue = "RELEASE_DESC") TitleSort sort,
            @Parameter(description = "쪽 번호입니다. 0부터 시작하고 기본값은 0입니다. 0보다 작으면 거절합니다.", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "한 쪽에 담을 작품 수입니다. 기본값은 20, 최소 1, 최대 100이고 범위를 넘으면 가장 가까운 끝값으로 맞춥니다.", example = "20")
            @RequestParam(defaultValue = "20") int size) {
        return catalogQueryService.page(query, lang, type, genre, status, animation, sort, page, size);
    }

    @Operation(
            summary = "장르 목록",
            description = "내부 장르 코드 전체와 장르별 작품 수를 한국어 이름 순서로 돌려줍니다. 작품 목록 화면의 장르 고르기에서 씁니다. "
                    + "운영 토큰 없이 부를 수 있습니다. 이 주소는 읽기 원천을 검사하지 않으므로 읽기 원천이 LEGACY여도 열려 있습니다. "
                    + "작품 수에는 삭제된 상태 DELETED 작품을 세지 않습니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "장르 목록입니다. 작품이 하나도 없는 장르도 작품 수 0으로 들어갑니다."),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/genres")
    public List<GenreRow> genres() {
        return catalogQueryService.genres();
    }

    @Operation(
            summary = "작품 상세",
            description = "작품 하나의 기본 정보와 외부 ID, 언어별 현지화, 지역별 공개 정보, 장르, 제작 국가, 시즌, 출연과 제작진을 한 번에 돌려줍니다. 작품 상세 화면에서 씁니다. "
                    + "운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절합니다. "
                    + "작품이 없거나 삭제된 상태 DELETED이면 T001 오류를 냅니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "작품 상세입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT titleId가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다. T001 TITLE_NOT_FOUND 작품이 없거나 삭제된 상태이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/titles/{titleId}")
    public TitleDetail detail(
            @Parameter(description = "작품 ID입니다.", example = "1", required = true)
            @PathVariable long titleId) {
        return catalogQueryService.detail(titleId);
    }

    @Operation(
            summary = "외부 ID로 작품 상세 찾기",
            description = "TMDB, IMDb, KOBIS 같은 외부 서비스의 ID로 연결된 작품을 찾아 작품 상세와 같은 형태로 돌려줍니다. 외부 서비스에서 넘어온 ID로 내부 작품을 찾을 때 씁니다. "
                    + "운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절합니다. "
                    + "작품에 붙은 외부 ID만 찾으므로 시즌, 회차, 인물에 붙은 ID로는 찾지 못합니다. 연결된 작품이 없거나 삭제된 상태이면 T001 오류를 냅니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "외부 ID에 연결된 작품 상세입니다."),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다. T001 TITLE_NOT_FOUND 그 제공처와 외부 ID로 연결된 작품이 없거나 삭제된 상태이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/by-external/{provider}/{externalId}")
    public TitleDetail byExternalId(
            @Parameter(description = "외부 ID 제공처입니다. TMDB_MOVIE는 TMDB 영화, TMDB_TV는 TMDB 시리즈, IMDB는 IMDb, KOBIS는 영화진흥위원회 영화 코드입니다. 대소문자는 가리지 않습니다. TMDB_PERSON은 인물용이라 작품을 찾지 못합니다.",
                    example = "TMDB_TV", required = true, schema = @Schema(allowableValues = {"TMDB_MOVIE", "TMDB_TV", "IMDB", "KOBIS"}))
            @PathVariable String provider,
            @Parameter(description = "그 제공처의 외부 ID입니다. 앞뒤 빈칸은 지우고 찾습니다. TMDB는 숫자, IMDb 작품은 tt로 시작하는 값, KOBIS는 숫자 8자리입니다.", example = "93405", required = true)
            @PathVariable String externalId) {
        return catalogQueryService.byExternalId(provider, externalId);
    }

    @Operation(
            summary = "우리 작품에서 함께 출연한 배우",
            description = "저장한 TMDB 출연진에서 이 인물과 같은 작품에 배우로 나온 사람을 찾아 함께 나온 작품 수가 많은 순서로 돌려줍니다. "
                    + "TMDB를 부르지 않고 데이터베이스만 읽습니다. 운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절합니다. "
                    + "자기 자신은 빼고 한 사람이 같은 작품에서 배역을 여럿 맡아도 한 편으로 셉니다. 회차 단위 출연은 저장하지 않으므로 같은 회차에 나왔는지는 가리지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "함께 출연한 배우 목록입니다. 저장한 출연진이 없으면 빈 배열입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT TMDB 인물 번호가 1보다 작으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/people/tmdb/{tmdbPersonId}/co-stars")
    public List<CoStarRow> coStars(
            @Parameter(description = "TMDB 인물 번호입니다.", example = "1253360", required = true)
            @PathVariable long tmdbPersonId,
            @Parameter(description = "가져올 최대 인원입니다. 1부터 100까지이고 벗어나면 가까운 끝값으로 맞춥니다.", example = "30")
            @RequestParam(defaultValue = "30") int limit) {
        return catalogQueryService.coStars(tmdbPersonId, limit);
    }

    @Operation(
            summary = "같은 회차에 함께 나온 배우",
            description = "저장한 TMDB 회차별 출연진에서 이 인물과 같은 회차에 고정 출연이나 특별 출연으로 나온 사람을 찾아 함께 나온 회차 수가 많은 순서로 돌려줍니다. "
                    + "TMDB를 부르지 않고 데이터베이스만 읽습니다. 운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절합니다. "
                    + "회차별 출연진을 받아 둔 시리즈만 셉니다. 영화는 회차가 없으므로 들어가지 않습니다. "
                    + "TMDB는 고정 출연진을 시즌 단위로 적어 두는 일이 많아 같은 시즌 고정 출연끼리는 그 시즌 모든 회차를 함께 나온 것으로 셉니다. 회차마다 다른 것은 특별 출연입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "같은 회차에 함께 나온 배우 목록입니다. 받아 둔 회차별 출연진이 없으면 빈 배열입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT TMDB 인물 번호가 1보다 작으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/people/tmdb/{tmdbPersonId}/episode-co-stars")
    public List<EpisodeCoStarRow> episodeCoStars(
            @Parameter(description = "TMDB 인물 번호입니다.", example = "1253360", required = true)
            @PathVariable long tmdbPersonId,
            @Parameter(description = "가져올 최대 인원입니다. 1부터 100까지이고 벗어나면 가까운 끝값으로 맞춥니다.", example = "30")
            @RequestParam(defaultValue = "30") int limit) {
        return catalogQueryService.episodeCoStars(tmdbPersonId, limit);
    }
}
