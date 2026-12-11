package com.sleekydz86.contentmeta.tmdb.presentation;

import com.sleekydz86.contentmeta.global.config.OpenApiConfig;
import com.sleekydz86.contentmeta.global.error.ApiError;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
import com.sleekydz86.contentmeta.tmdb.application.ApplyRevertCommand;
import com.sleekydz86.contentmeta.tmdb.application.TmdbCreditCollector;
import com.sleekydz86.contentmeta.tmdb.application.TmdbEpisodeCreditCollector;
import com.sleekydz86.contentmeta.tmdb.application.TmdbEpisodeCreditService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbPersonCollector;
import com.sleekydz86.contentmeta.tmdb.application.TmdbPersonProfileService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.RelationCandidateRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "TMDB 연동", description = "TMDB 키 설정 여부 확인, 작품에 연결된 TMDB 상세 보기, TMDB 연결 후보 검색, TMDB 정보 반영을 맡는 주소입니다. TMDB 키는 환경변수 TMDB_API_KEY로 넣고, 키가 없으면 configured가 false로 나옵니다. TMDB 호출은 데이터베이스 트랜잭션 밖에서 하고, 반영할 때 데이터베이스에 쓰는 부분만 트랜잭션 안에서 합니다. TMDB 응답은 서버 안에 정해진 시간 동안 보관해 같은 요청은 다시 부르지 않습니다.")
@RestController
public class TmdbController {

    private final TmdbService tmdbService;
    private final TmdbCreditCollector tmdbCreditCollector;
    private final TmdbPersonProfileService personProfileService;
    private final TmdbPersonCollector personCollector;
    private final TmdbEpisodeCreditService episodeCreditService;
    private final TmdbEpisodeCreditCollector episodeCreditCollector;

    public TmdbController(TmdbService tmdbService, TmdbCreditCollector tmdbCreditCollector, TmdbPersonProfileService personProfileService,
                          TmdbPersonCollector personCollector, TmdbEpisodeCreditService episodeCreditService,
                          TmdbEpisodeCreditCollector episodeCreditCollector) {
        this.tmdbService = tmdbService;
        this.tmdbCreditCollector = tmdbCreditCollector;
        this.personProfileService = personProfileService;
        this.personCollector = personCollector;
        this.episodeCreditService = episodeCreditService;
        this.episodeCreditCollector = episodeCreditCollector;
    }

    @Operation(
            summary = "TMDB 설정 상태",
            description = "서버에 TMDB 키가 설정되어 있는지와 TMDB를 부를 때 쓰는 언어를 돌려줍니다. 화면이 TMDB 버튼을 보여 줄지 정할 때 씁니다. "
                    + "운영 토큰 없이 부를 수 있고 읽기 원천도 검사하지 않습니다. 키 값은 돌려주지 않습니다. TMDB를 실제로 부르지 않고 데이터도 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "TMDB 설정 상태입니다. 환경변수 TMDB_API_KEY가 비어 있으면 configured가 false입니다."),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/api/catalog/tmdb/status")
    public TmdbViews.Status status() {
        return tmdbService.status();
    }

    @Operation(
            summary = "작품에 연결된 TMDB 상세 보기",
            description = "작품에 연결된 TMDB_MOVIE나 TMDB_TV 외부 ID로 TMDB 상세를 불러와 돌려줍니다. 작품 상세 화면에서 TMDB 정보를 함께 보여 줄 때 씁니다. "
                    + "운영 토큰 없이 부를 수 있습니다. 읽기 원천이 LEGACY이면 M005 오류로 거절하고, 작품이 없거나 삭제된 상태이면 T001 오류를 냅니다. "
                    + "TMDB 키가 없으면 오류 없이 configured false, linked false로 돌려줍니다. 키는 있지만 작품에 TMDB 연결이 없으면 configured true, linked false로 돌려줍니다. "
                    + "연결이 있으면 TMDB_TV는 TMDB 시리즈 상세를, 그 밖에는 TMDB 영화 상세를 서버에 설정된 언어로 불러옵니다. 불러온 응답은 정해진 시간 동안 보관해 다시 쓰고, 이 주소는 데이터베이스를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "TMDB 상세입니다. 키가 없거나 연결이 없으면 configured와 linked만 채우고 나머지는 비어 있습니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT titleId가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M005 READ_SOURCE_LEGACY 읽기 원천이 아직 LEGACY이면 납니다. T001 TITLE_NOT_FOUND 작품이 없거나 삭제된 상태이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB_UNAVAILABLE TMDB가 응답하지 않거나, 빈 응답을 주거나, 그 ID가 TMDB에 없거나, TMDB가 키를 거절하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/api/catalog/titles/{titleId}/tmdb")
    public TmdbViews.Title title(
            @Parameter(description = "작품 ID입니다.", example = "1", required = true)
            @PathVariable long titleId) {
        return tmdbService.titleView(titleId);
    }

    @Operation(
            summary = "TMDB 연결 후보 검색",
            description = "TMDB에서 제목으로 영화나 시리즈를 찾아 연결 후보를 최대 20개 돌려줍니다. 운영자가 아직 TMDB 연결이 없는 작품에 맞는 TMDB ID를 고를 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. 읽기 원천은 검사하지 않습니다. "
                    + "TMDB 키가 없으면 D001 오류를 냅니다. 성인물은 빼고 찾고, 서버에 설정된 언어로 찾습니다. "
                    + "각 후보에는 그 TMDB ID가 이미 어느 작품에 연결되어 있으면 그 작품 ID가 linkedTitleId로 붙습니다. 검색만 하고 연결은 하지 않으므로, 연결은 외부 ID 연결 주소로 따로 합니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "TMDB 연결 후보 목록입니다. 찾은 것이 없으면 빈 목록입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT query가 없거나 빈칸뿐이거나, year가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB_UNAVAILABLE TMDB가 응답하지 않거나, 빈 응답을 주거나, TMDB가 키를 거절하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "D001 TMDB_NOT_CONFIGURED 서버에 TMDB 키가 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/search")
    public List<TmdbViews.Candidate> search(
            @Parameter(description = "찾을 종류입니다. SERIES이면 TMDB 시리즈에서, 그 밖의 값이면 TMDB 영화에서 찾습니다. 대소문자는 가리지 않고 기본값은 MOVIE입니다.",
                    example = "MOVIE", schema = @Schema(allowableValues = {"MOVIE", "SERIES"}, defaultValue = "MOVIE"))
            @RequestParam(defaultValue = "MOVIE") String type,
            @Parameter(description = "찾을 제목입니다. 꼭 넣어야 하고 앞뒤 빈칸은 지우고 찾습니다.", example = "유체이탈자", required = true)
            @RequestParam String query,
            @Parameter(description = "공개 연도입니다. 영화는 개봉 연도, 시리즈는 첫 방영 연도로 좁힙니다. 비우면 연도 조건 없이 찾습니다.", example = "2021")
            @RequestParam(required = false) Integer year) {
        return tmdbService.search(type, query, year);
    }

    @Operation(
            summary = "TMDB 정보 반영",
            description = "작품에 연결된 TMDB 상세를 불러와 포스터, IMDb ID, 영어 현지화만 새 작품 메타에 반영합니다. 운영자가 TMDB 상세를 확인한 뒤 반영 버튼을 누를 때 씁니다. fields로 항목을 고르면 고른 항목만 반영하고 비우면 세 항목을 모두 반영합니다. 반영 전에는 미리 보기 주소로 바꾸기 전과 후를 볼 수 있습니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. 읽기 원천은 검사하지 않습니다. "
                    + "작품이 없거나 삭제된 상태이면 T001, 작품에 TMDB_MOVIE나 TMDB_TV 연결이 없으면 D002, TMDB 키가 없으면 D001 오류를 냅니다. "
                    + "먼저 데이터베이스 트랜잭션 밖에서 TMDB 상세를 서버 설정 언어와 영어 en-US로 한 번씩 불러오되 보관해 둔 응답이 있으면 그것을 쓰고, 그다음 트랜잭션 하나 안에서 프로시저 sp_title_tmdb_apply만 부릅니다. "
                    + "포스터는 값이 지금과 다를 때만 바꾸고 메타 버전을 1 올립니다. IMDb ID는 작품에 IMDb 연결이 아직 없고 같은 IMDb ID를 다른 대상이 쓰지 않을 때만 연결 방법 API, 확인됨 표시 0으로 연결하며, 이미 연결된 외부 ID는 덮어쓰지 않습니다. "
                    + "영어 현지화는 없으면 출처 TMDB로 새로 만들고, 출처가 TMDB이면 제목과 줄거리를 바꾸고, 출처가 LEGACY이면 비어 있는 줄거리만 채우고, 출처가 MANUAL이면 그대로 둡니다. "
                    + "원제, 공개일, 상영 시간, 상태는 원본과 새 메타를 대조하는 기준 값이라 바꾸지 않습니다. 무엇을 반영하고 무엇을 건너뛰었는지는 note에 담기고 작업 로그에도 남습니다. "
                    + "작업자 이름은 X-Worker 머리글 값을 씁니다. 같은 요청을 다시 보내면 이미 반영된 값은 같음이나 이미 연결됨으로 건너뛰고, 출처가 TMDB인 영어 현지화는 다시 덮어씁니다.")
    @Parameter(name = "X-Worker", in = ParameterIn.HEADER, required = false,
            description = "작업 로그에 남길 작업자 이름입니다. URL 인코딩한 값도 풀어서 씁니다. 비우면 관리자로 남깁니다.", example = "운영자")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "반영 결과입니다. note에 반영 내역과 건너뛴 내역이 옵니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT titleId가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "T001 TITLE_NOT_FOUND 작품이 없거나 삭제된 상태이면 납니다. D002 TMDB_NOT_LINKED 작품에 TMDB_MOVIE나 TMDB_TV 외부 ID가 연결되어 있지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 PROCEDURE_FAILED 프로시저가 거절하면 납니다. detail에 sp_title_tmdb_apply와 한국어 사유가 옵니다. 포스터 경로 형식이 맞지 않는 경우, 작품이 그사이 없어지거나 삭제된 경우, 데이터베이스 오류가 난 경우입니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB_UNAVAILABLE TMDB가 응답하지 않거나, 빈 응답을 주거나, 연결된 ID가 TMDB에 없거나, TMDB가 키를 거절하면 납니다. 이때 데이터베이스는 바뀌지 않습니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "D001 TMDB_NOT_CONFIGURED 서버에 TMDB 키가 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/titles/{titleId}/apply")
    public TmdbViews.ApplyResult apply(
            @Parameter(description = "TMDB 정보를 반영할 작품 ID입니다.", example = "1", required = true)
            @PathVariable long titleId,
            @Parameter(description = "반영할 항목입니다. POSTER, IMDB, EN_LOCALIZATION 가운데 여러 개를 줄 수 있고 비우면 모두 반영합니다.", example = "POSTER")
            @RequestParam(required = false) Set<String> fields) {
        return tmdbService.apply(titleId, fields);
    }

    @Operation(
            summary = "TMDB 인물 정보 저장",
            description = "TMDB에서 인물 소개, 생일, 세상을 떠난 날, 태어난 곳, 주로 하는 일, IMDb 인물 번호, 출연작과 제작 참여작 전체를 받아 저장합니다. "
                    + "우리 자료에 있는 인물만 저장합니다. 출연진을 받아 만든 인물이거나 인물 검토에서 TMDB 인물 번호를 붙인 인물이어야 합니다. "
                    + "출연작은 통째로 바꾸므로 여러 번 불러도 결과가 같습니다. IMDb 번호가 다른 대상에 붙어 있으면 건너뜁니다. 인물 이름은 바꾸지 않습니다. "
                    + "TMDB 호출은 트랜잭션 밖에서 하고 저장은 프로시저 sp_person_tmdb_profile_apply가 맡습니다. 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "저장 결과입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 우리 자료에 없는 TMDB 인물이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB가 응답하지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/people/{tmdbPersonId}/profile")
    public TmdbViews.PersonProfileResult applyPersonProfile(
            @Parameter(description = "TMDB 인물 번호입니다.", example = "1253360", required = true)
            @PathVariable long tmdbPersonId) {
        return personProfileService.apply(tmdbPersonId);
    }

    @Operation(
            summary = "TMDB 인물 정보 한꺼번에 받기 시작",
            description = "출연진을 받아 만든 TMDB 인물의 소개와 출연작 전체를 뒤에서 한 명씩 받아 저장합니다. 바로 202와 진행 상황을 돌려줍니다. "
                    + "onlyMissing이 true이면 아직 받지 않은 인물만 고릅니다. 한 번에 2000명까지 고릅니다. 이미 받는 중이면 B001로 거절합니다. 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "시작했습니다. 진행 상황은 같은 주소를 GET으로 읽습니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "B001 이미 받는 중이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/people/profiles")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TmdbViews.PersonCollectProgress startPersonCollect(
            @Parameter(description = "아직 받지 않은 인물만 고르면 true입니다.", example = "true")
            @RequestParam(defaultValue = "true") boolean onlyMissing,
            @Parameter(description = "고를 최대 인물 수입니다. 1부터 2000까지입니다.", example = "300")
            @RequestParam(defaultValue = "300") int limit) {
        return personCollector.start(onlyMissing, limit);
    }

    @Operation(summary = "TMDB 인물 정보 한꺼번에 받기 진행 상황", description = "처리한 인물 수, 저장한 출연작 줄 수, 실패한 인물을 돌려줍니다. 운영 토큰이 있어야 합니다.")
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/people/profiles")
    public TmdbViews.PersonCollectProgress personCollectProgress() {
        return personCollector.progress();
    }

    @Operation(
            summary = "TMDB 회차별 출연진 저장",
            description = "TMDB 시리즈에 연결된 작품 하나의 모든 시즌과 회차를 돌며 회차마다 고정 출연진과 특별 출연진을 받아 저장합니다. "
                    + "시즌마다 그 시즌의 회차별 출연진을 통째로 바꾸므로 여러 번 불러도 결과가 같습니다. 회차가 많으면 오래 걸리니 여러 작품은 한꺼번에 받기를 씁니다. "
                    + "TMDB 호출은 트랜잭션 밖에서 하고 시즌 하나를 저장하는 부분만 트랜잭션 안에서 합니다. 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "저장한 시즌, 회차, 줄 수입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "작품이 없거나 TMDB 시리즈에 연결되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/titles/{titleId}/episode-credits")
    public TmdbViews.EpisodeCreditResult applyEpisodeCredits(
            @Parameter(description = "작품 번호입니다.", example = "11", required = true)
            @PathVariable long titleId) {
        return episodeCreditService.apply(titleId, WorkerContext.current());
    }

    @Operation(
            summary = "TMDB 회차별 출연진 한꺼번에 받기",
            description = "TMDB 시리즈에 연결된 작품을 골라 뒤에서 하나씩 회차별 출연진을 받아 저장합니다. 바로 202로 돌려주고 진행 상황은 같은 주소를 GET으로 읽습니다. "
                    + "한 작품이 실패해도 다음 작품으로 넘어가고 실패한 작품은 진행 상황에 남깁니다. 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "시작했습니다. 진행 상황은 같은 주소를 GET으로 읽습니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "B001 이미 받는 중이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/titles/episode-credits")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TmdbViews.EpisodeCreditProgress startEpisodeCreditCollect(
            @Parameter(description = "아직 회차별 출연진이 없는 작품만 고르면 true입니다.", example = "true")
            @RequestParam(defaultValue = "true") boolean onlyMissing,
            @Parameter(description = "고를 최대 작품 수입니다. 1부터 200까지입니다.", example = "50")
            @RequestParam(defaultValue = "50") int limit) {
        return episodeCreditCollector.start(onlyMissing, limit);
    }

    @Operation(summary = "TMDB 회차별 출연진 한꺼번에 받기 진행 상황", description = "처리한 작품 수, 받은 회차 수, 저장한 줄 수, 실패한 작품을 돌려줍니다. 운영 토큰이 있어야 합니다.")
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/titles/episode-credits")
    public TmdbViews.EpisodeCreditProgress episodeCreditProgress() {
        return episodeCreditCollector.progress();
    }

    @Operation(
            summary = "TMDB 반영 되돌리기",
            description = "TMDB 반영으로 바뀐 포스터, IMDb 연결, 영어 현지화를 반영하기 전 값으로 되돌립니다. 반영하기 전 값은 부르는 쪽이 반영 직전에 남긴 값을 넣습니다. "
                    + "백오피스의 승인한 변경 되돌리기가 이 주소를 부릅니다. 실제 처리는 프로시저 sp_title_tmdb_apply_revert가 맡고 작업 로그에 남습니다. "
                    + "IMDb 연결은 TMDB 반영이 만든 연결만 떼고 운영자가 붙인 연결은 그대로 둡니다. 운영자 값인 영어 현지화는 어떤 경우에도 덮지 않습니다. hadPoster, hadImdb, hadEnglish가 빠지면 400으로 거절합니다. 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "되돌린 내역입니다. note에 항목마다 되돌림이나 그대로 둠이 들어갑니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "T001 작품이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 포스터 경로 형식이 틀리거나 영어 제목이나 출처가 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/titles/{titleId}/apply-revert")
    public TmdbViews.ApplyResult revertApply(
            @Parameter(description = "되돌릴 작품 번호입니다.", example = "9", required = true)
            @PathVariable long titleId,
            @RequestBody ApplyRevertCommand command) {
        return tmdbService.revertApply(titleId, command);
    }

    @Operation(
            summary = "TMDB 반영 미리 보기",
            description = "연결된 TMDB에서 포스터, IMDb 번호, 영어 제목과 줄거리를 받아 지금 값과 항목마다 견줍니다. 데이터를 바꾸지 않습니다. "
                    + "운영자가 고친 영어 값과 이미 연결된 IMDb 번호는 KEEP으로, 다른 작품에 붙은 IMDb 번호는 BLOCKED로 알려 줍니다. "
                    + "TMDB 호출은 트랜잭션 밖에서 하고 응답은 정해진 시간 동안 보관합니다. 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "세 항목의 바꾸기 전과 후입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "T001 작품이 없거나 D002 TMDB 연결이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB가 응답하지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/titles/{titleId}/apply-preview")
    public TmdbViews.ApplyPreview applyPreview(
            @Parameter(description = "미리 볼 작품 번호입니다.", example = "9", required = true)
            @PathVariable long titleId) {
        return tmdbService.applyPreview(titleId);
    }

    @Operation(
            summary = "TMDB 출연진 저장",
            description = "작품에 연결된 TMDB의 배우, 감독, 작가, 기획, 그 밖의 제작진을 받아 TMDB 출연진 표에 저장합니다. "
                    + "영화는 상세에 붙은 출연진을, 시리즈는 모든 시즌을 합친 출연진을 씁니다. TMDB 호출은 데이터베이스 트랜잭션 밖에서 하고 저장만 프로시저 sp_title_tmdb_credit_apply 하나가 합니다. "
                    + "사람은 TMDB 인물 번호로 가르고 이름만 같은 예전 인물과는 합치지 않습니다. 한 사람의 여러 배역과 여러 일을 모두 남깁니다. "
                    + "작품의 TMDB 출연진을 통째로 바꾸므로 여러 번 불러도 결과가 같고, 예전 자료의 출연진은 건드리지 않습니다. 배우는 앞에서 200명까지, 전체는 500줄까지 저장합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "받은 줄 수와 저장한 줄 수입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "T001 작품이 없거나 D002 TMDB 연결이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 프로시저가 거절하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB가 응답하지 않으면 납니다. 이때 데이터베이스는 바뀌지 않습니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/titles/{titleId}/credits")
    public TmdbViews.CreditResult applyCredits(
            @Parameter(description = "출연진을 저장할 작품 번호입니다.", example = "9", required = true)
            @PathVariable long titleId) {
        return tmdbService.applyCredits(titleId);
    }

    @Operation(
            summary = "TMDB 출연진과 관계 한꺼번에 받기 시작",
            description = "TMDB에 연결된 작품을 작품 번호 순서로 골라 작품마다 TMDB 출연진과 비슷한 작품과 추천 작품 저장을 뒤에서 차례로 합니다. 부르면 바로 돌아오고 진행 상태는 조회 주소로 봅니다. "
                    + "onlyMissing이 true이면 출연진이나 관계를 아직 받지 않은 작품만, false이면 연결된 작품 모두를 다시 받습니다. 다시 받으면 인물 사진도 새로 채웁니다. "
                    + "작품마다 TMDB 호출은 트랜잭션 밖에서 하고 저장은 작품마다 따로 합니다. 한 작품이 실패해도 그 작품의 기존 출연진은 남고 나머지는 계속합니다. "
                    + "한 번에 200편까지 하고 이미 받는 중이면 B001로 거절합니다. 진행 상태는 서버 메모리에만 있어 서버를 다시 띄우면 사라집니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "시작했습니다. 고른 작품 수가 담긴 처음 진행 상태입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "B001 이미 받는 중이면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "D001 TMDB 키가 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @PostMapping("/api/admin/tmdb/credits")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TmdbViews.CreditCollectProgress startCreditCollect(
            @Parameter(description = "true이면 출연진이나 관계를 아직 받지 않은 작품만 고릅니다.", example = "true")
            @RequestParam(defaultValue = "true") boolean onlyMissing,
            @Parameter(description = "한 번에 처리할 작품 수입니다. 1부터 200까지이고 벗어나면 가까운 끝값으로 맞춥니다.", example = "200")
            @RequestParam(defaultValue = "200") int limit) {
        return tmdbCreditCollector.start(onlyMissing, limit);
    }

    @Operation(
            summary = "TMDB 출연진과 관계 한꺼번에 받기 진행 상태",
            description = "마지막으로 시작한 TMDB 출연진과 관계 한꺼번에 받기의 진행 상태를 돌려줍니다. 데이터를 바꾸지 않습니다. 운영 토큰이 있어야 합니다. "
                    + "서버를 다시 띄운 뒤 아직 시작하지 않았으면 IDLE입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "진행 상태입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/credits")
    public TmdbViews.CreditCollectProgress creditCollectProgress() {
        return tmdbCreditCollector.progress();
    }

    @Operation(
            summary = "등록 후보 작품",
            description = "저장한 TMDB 비슷한 작품과 추천 작품 가운데 우리 작품에 없는 작품을 가리킨 우리 작품 수가 많은 순서로 돌려줍니다. "
                    + "TMDB를 부르지 않고 데이터베이스만 읽습니다. 운영 토큰이 있어야 합니다. 영화와 시리즈는 TMDB 번호가 같아도 따로 셉니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "등록 후보 목록입니다. 저장한 관계가 없으면 빈 배열입니다."),
            @ApiResponse(responseCode = "401", description = "C401 운영 토큰이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/relation-candidates")
    public List<RelationCandidateRow> relationCandidates(
            @Parameter(description = "가져올 최대 작품 수입니다. 1부터 200까지이고 벗어나면 가까운 끝값으로 맞춥니다.", example = "50")
            @RequestParam(defaultValue = "50") int limit) {
        return tmdbService.relationCandidates(limit);
    }

    @Operation(
            summary = "빠진 회차 찾기",
            description = "작품에 연결된 TMDB_TV 시리즈의 한 시즌 회차와 내부 회차를 견주어, TMDB에는 있는데 내부에 없는 회차를 초안으로 돌려줍니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 작품에 TMDB_TV 연결이 없으면 D002, TMDB 키가 없으면 D001 오류를 냅니다. "
                    + "TMDB 호출은 데이터베이스 트랜잭션 밖에서 하고 응답은 정해진 시간 동안 보관합니다. 데이터를 바꾸지 않습니다. 넣기는 회차 넣기 주소로 따로 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "견준 결과입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT 시즌 번호가 범위를 벗어나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "T001 작품이 없거나 삭제되었으면, D002 TMDB_TV 연결이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "D003 TMDB가 응답하지 않거나 그 시즌이 TMDB에 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "D001 서버에 TMDB 키가 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
    @GetMapping("/api/admin/tmdb/titles/{titleId}/seasons/{seasonNo}/episode-gap")
    public TmdbViews.EpisodeGap episodeGap(
            @Parameter(description = "작품 ID입니다.", example = "9", required = true) @PathVariable long titleId,
            @Parameter(description = "시즌 번호입니다. 0은 스페셜입니다.", example = "1", required = true) @PathVariable int seasonNo) {
        return tmdbService.episodeGap(titleId, seasonNo);
    }
}
