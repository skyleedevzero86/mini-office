package com.sleekydz86.contentmeta.catalog.presentation;

import com.sleekydz86.contentmeta.catalog.application.CatalogEditService;
import com.sleekydz86.contentmeta.catalog.application.EpisodeCommand;
import com.sleekydz86.contentmeta.catalog.application.ExternalIdCommand;
import com.sleekydz86.contentmeta.catalog.application.LocalizationCommand;
import com.sleekydz86.contentmeta.catalog.application.SeasonEpisodes;
import com.sleekydz86.contentmeta.global.config.OpenApiConfig;
import com.sleekydz86.contentmeta.global.error.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "작품 편집", description = "운영자가 작품, 시즌, 회차, 인물의 외부 ID 연결과 작품의 언어별 현지화를 직접 등록, 수정, 삭제하는 주소입니다. X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 실제 처리는 데이터베이스 프로시저 sp_external_id_cud와 sp_localization_cud가 맡습니다. 처리한 내용은 작업 로그 work_log에 작업자 이름과 접속 주소와 함께 남습니다.")
@SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
@RestController
@RequestMapping("/api/admin/catalog")
public class CatalogAdminController {

    private final CatalogEditService catalogEditService;

    public CatalogAdminController(CatalogEditService catalogEditService) {
        this.catalogEditService = catalogEditService;
    }

    @Operation(
            summary = "외부 ID 연결, 수정, 끊기",
            description = "작품, 시즌, 회차, 인물 하나에 TMDB, IMDb, KOBIS 외부 ID를 연결하거나 바꾸거나 끊습니다. 운영자가 상세 화면에서 외부 ID를 직접 고칠 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. 읽기 원천과 상관없이 부를 수 있습니다. "
                    + "operation이 C이면 새로 연결하는데, 같은 대상과 같은 제공처에 이미 외부 ID가 연결되어 있으면 덮어쓰지 않고 수정 U를 쓰라는 오류로 거절합니다. "
                    + "U이면 같은 대상과 같은 제공처에 이미 있는 외부 ID를 운영자 값으로 바꾸고, 바꿀 연결이 없으면 거절합니다. D이면 연결을 끊고, 끊을 연결이 없으면 거절합니다. "
                    + "C와 U에서는 제공처별 형식을 검사합니다. TMDB_MOVIE와 TMDB_TV는 숫자이고 작품, 시즌, 회차에만, TMDB_PERSON은 숫자이고 인물에만, IMDB는 작품이면 tt 뒤에 숫자 일곱 자리 이상, 인물이면 nm 뒤에 숫자 일곱 자리 이상, KOBIS는 숫자 8자리이고 작품에만 붙습니다. "
                    + "같은 제공처의 같은 외부 ID가 이미 다른 대상에 붙어 있으면 어느 쪽이 맞는지 사람이 정해야 하므로 거절합니다. "
                    + "C와 U로 남긴 연결은 연결 방법 MANUAL, 확인됨 표시 verified 1로 저장됩니다. 인물에 외부 ID가 붙으면 이름만 있는 인물 표시 nameOnly를 끄고, 인물의 외부 ID가 모두 끊기면 다시 켭니다. "
                    + "처리 내용은 작업 로그에 남고, 작업자 이름은 X-Worker 머리글 값을 씁니다. 같은 요청을 다시 보내면 C는 이미 연결되었다는 오류, D는 끊을 연결이 없다는 오류로 거절되고 U는 같은 값으로 다시 저장합니다.")
    @Parameter(name = "X-Worker", in = ParameterIn.HEADER, required = false,
            description = "작업 로그에 남길 작업자 이름입니다. URL 인코딩한 값도 풀어서 씁니다. 비우면 관리자로 남깁니다.", example = "운영자")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "처리가 끝났습니다. 응답 본문은 없습니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT operation이 C, U, D가 아니거나, entityType이나 provider가 비어 있거나, 요청 본문을 읽을 수 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 PROCEDURE_FAILED 프로시저가 거절하면 납니다. detail에 sp_external_id_cud와 한국어 사유가 옵니다. 대상 유형이나 제공처가 잘못된 경우, 대상이 없거나 삭제된 경우, 외부 ID 형식이 맞지 않는 경우, 같은 외부 ID가 다른 대상에 이미 연결된 경우, C인데 같은 대상과 제공처에 이미 연결이 있는 경우, U나 D인데 그 연결이 없는 경우, 데이터베이스 오류가 난 경우입니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/external-ids")
    public ResponseEntity<Void> externalId(@RequestBody ExternalIdCommand command) {
        catalogEditService.externalId(command);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "현지화 등록, 수정, 삭제",
            description = "작품 하나의 언어별 현지화 제목과 줄거리를 등록하거나 바꾸거나 지웁니다. 운영자가 상세 화면에서 번역 제목이나 줄거리를 직접 고칠 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. 읽기 원천과 상관없이 부를 수 있습니다. "
                    + "언어 코드는 ko, en, zh-TW처럼 소문자 두 글자이거나 그 뒤에 빼기 표시와 대문자 두 글자가 붙은 형식이어야 합니다. 작품이 없거나 삭제된 상태이면 거절합니다. "
                    + "operation이 C이면 새로 등록하는데, 같은 작품에 그 언어가 이미 있으면 덮어쓰지 않고 수정 U를 쓰라는 오류로 거절합니다. "
                    + "U이면 이미 있는 그 언어 현지화의 제목과 줄거리를 바꾸고, 바꿀 현지화가 없으면 거절합니다. C와 U에서는 현지화 제목이 비어 있으면 거절하고, 줄거리를 비우면 줄거리를 비운 채로 저장합니다. "
                    + "D이면 그 언어 현지화를 지우는데, 한국어 ko는 한국 서비스에 꼭 필요해서 지울 수 없습니다. "
                    + "C와 U로 저장한 현지화는 출처 source가 MANUAL이 됩니다. source가 MANUAL인 현지화는 이후 레거시 동기화와 TMDB 반영이 덮어쓰지 않습니다. "
                    + "성공하면 작품의 메타 버전 metaVersion이 1 올라가고 처리 내용이 작업 로그에 남습니다. 작업자 이름은 X-Worker 머리글 값을 씁니다. "
                    + "같은 요청을 다시 보내면 C는 이미 등록된 언어라는 오류, D는 삭제할 현지화가 없다는 오류로 거절되고, U는 같은 값으로 다시 저장하며 메타 버전이 또 올라갑니다.")
    @Parameter(name = "X-Worker", in = ParameterIn.HEADER, required = false,
            description = "작업 로그에 남길 작업자 이름입니다. URL 인코딩한 값도 풀어서 씁니다. 비우면 관리자로 남깁니다.", example = "운영자")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "처리가 끝났습니다. 응답 본문은 없습니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT operation이 C, U, D가 아니거나, langCode가 비어 있거나, 요청 본문을 읽을 수 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 PROCEDURE_FAILED 프로시저가 거절하면 납니다. detail에 sp_localization_cud와 한국어 사유가 옵니다. 언어 코드 형식이 틀린 경우, 작품이 없거나 삭제된 경우, C나 U인데 현지화 제목이 빈 경우, C인데 그 언어가 이미 있는 경우, U나 D인데 그 언어 현지화가 없는 경우, 한국어를 지우려는 경우, 데이터베이스 오류가 난 경우입니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/localizations")
    public ResponseEntity<Void> localization(@RequestBody LocalizationCommand command) {
        catalogEditService.localization(command);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "시즌의 회차 목록",
            description = "작품 하나의 시즌 하나가 있는지와 그 시즌의 회차를 회차 번호 순서로 돌려줍니다. 빠진 회차를 넣기 전과 뒤에 견줄 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 시즌이 없으면 seasonExists가 false이고 빈 목록입니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "회차 목록입니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/titles/{titleId}/seasons/{seasonNo}/episodes")
    public SeasonEpisodes episodes(
            @Parameter(description = "작품 ID입니다.", example = "9", required = true) @PathVariable long titleId,
            @Parameter(description = "시즌 번호입니다.", example = "1", required = true) @PathVariable int seasonNo) {
        return catalogEditService.episodes(titleId, seasonNo);
    }

    @Operation(
            summary = "회차 넣기와 지우기",
            description = "시리즈 작품의 시즌에 회차 하나를 넣거나 지웁니다. TMDB와 견주어 빠진 회차를 승인을 받아 넣거나, 넣은 회차를 되돌릴 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. C에서 시즌이 아직 없으면 시즌을 먼저 만들고, 같은 번호 회차가 이미 있으면 거절합니다. "
                    + "D에서 외부 ID가 붙은 회차는 지우지 않습니다. dropEmptySeason이 참이면 회차가 하나도 남지 않은 시즌도 지웁니다. "
                    + "원제, 공개일, 상영 시간, 상태는 바꾸지 않습니다. 성공하면 작품의 메타 버전이 1 올라가고 작업 로그에 남습니다.")
    @Parameter(name = "X-Worker", in = ParameterIn.HEADER, required = false,
            description = "작업 로그에 남길 작업자 이름입니다. URL 인코딩한 값도 풀어서 씁니다. 비우면 관리자로 남깁니다.", example = "운영자")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "처리가 끝났습니다. 응답 본문은 없습니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT operation이 C나 D가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 PROCEDURE_FAILED 프로시저가 거절하면 납니다. 작품이 없거나 시리즈가 아닌 경우, 번호가 범위를 벗어난 경우, 이미 있는 회차를 넣으려는 경우, 없는 회차나 외부 ID가 붙은 회차를 지우려는 경우입니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/episodes")
    public ResponseEntity<Void> episode(@RequestBody EpisodeCommand command) {
        catalogEditService.episode(command);
        return ResponseEntity.noContent().build();
    }
}
