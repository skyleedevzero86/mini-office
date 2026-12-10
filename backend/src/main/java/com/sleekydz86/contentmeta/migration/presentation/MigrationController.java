package com.sleekydz86.contentmeta.migration.presentation;

import com.sleekydz86.contentmeta.global.config.OpenApiConfig;
import com.sleekydz86.contentmeta.global.error.ApiError;
import com.sleekydz86.contentmeta.migration.application.MigrationService;
import com.sleekydz86.contentmeta.migration.application.ReadSourceSwitch;
import com.sleekydz86.contentmeta.migration.domain.BackfillResult;
import com.sleekydz86.contentmeta.migration.domain.MigrationMode;
import com.sleekydz86.contentmeta.migration.domain.PrecheckResult;
import com.sleekydz86.contentmeta.migration.domain.ReadSource;
import com.sleekydz86.contentmeta.migration.domain.SyncResult;
import com.sleekydz86.contentmeta.migration.domain.VerifyResult;
import com.sleekydz86.contentmeta.migration.infrastructure.IssueRow;
import com.sleekydz86.contentmeta.migration.infrastructure.IssueSummaryRow;
import com.sleekydz86.contentmeta.migration.infrastructure.MigrationRunRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "이관 실행", description = "레거시 movies, MergedTVShow, cartoon_video 테이블을 새 작품 구조로 옮기는 이관 작업을 만들고 실행합니다. "
        + "작업은 BACKFILL, SYNC, VERIFY 세 종류이고, 사전 점검과 백필은 BACKFILL 작업, 변경분 동기화는 SYNC 작업, 대조는 VERIFY 작업에서만 됩니다. "
        + "작업 상태는 CREATED 대기, RUNNING 실행 중, COMPLETED 완료, COMPLETED_WITH_ISSUES 검증 오류나 대조 차이가 남은 완료, FAILED 실패 다섯 가지입니다. "
        + "백필과 동기화는 같은 sp_validate_legacy_keys 로 검증하고 같은 sp_upsert_legacy_keys 로 적재합니다. "
        + "읽기 원천은 최근 대조 결과가 누락 0, 불일치 0, 고아 0 일 때만 NEW 로 바꿀 수 있습니다. "
        + "모든 주소는 X-Admin-Token 머리글이 필요하고, 작업자 이름 머리글 X-Worker 는 이 묶음에서 읽지 않습니다.")
@SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
@RestController
@RequestMapping("/api/admin/migration")
public class MigrationController {

    private final MigrationService migrationService;
    private final ReadSourceSwitch readSourceSwitch;

    public MigrationController(MigrationService migrationService, ReadSourceSwitch readSourceSwitch) {
        this.migrationService = migrationService;
        this.readSourceSwitch = readSourceSwitch;
    }

    @Operation(summary = "이관 작업 만들기", description = "새 이관 작업 한 건을 CREATED 상태로 만들고 만든 작업을 돌려줍니다. "
            + "사전 점검과 백필을 하려면 BACKFILL, 레거시 변경분을 반영하려면 SYNC, 원본과 신규를 대조하려면 VERIFY 로 만듭니다. "
            + "작업만 만들고 데이터는 아직 옮기지 않습니다. 설명을 비우면 작업 종류의 기본 이름인 기존 데이터 묶음 적재, 레거시 변경분 반영, 원본·신규 대조 가운데 하나가 들어갑니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 승인 절차와 멱등 키 머리글은 없어서 다시 보내면 작업이 하나 더 생깁니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "만든 이관 작업을 돌려줍니다. status 는 CREATED 입니다."),
            @ApiResponse(responseCode = "400", description = "C001 mode 가 없거나 BACKFILL, SYNC, VERIFY 가 아니거나, batchSize 가 1부터 5000 사이가 아니거나 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 저장에 실패하면 납니다. 설명이 200자를 넘으면 저장에 실패해 이 오류가 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/runs")
    public MigrationRunRow createRun(
            @Parameter(description = "작업 종류입니다. BACKFILL 은 기존 데이터를 묶음 단위로 적재, SYNC 는 레거시 변경분 반영, VERIFY 는 원본과 신규 대조입니다.",
                    example = "BACKFILL", required = true, schema = @Schema(allowableValues = {"BACKFILL", "SYNC", "VERIFY"}))
            @RequestParam MigrationMode mode,
            @Parameter(description = "작업 설명입니다. 최대 200자이고, 비우면 작업 종류의 기본 이름이 들어갑니다.", example = "1차 전체 백필")
            @RequestParam(required = false) String description,
            @Parameter(description = "묶음 하나에서 원본 테이블마다 꺼낼 최대 행 수입니다. 기본값 500, 최소 1, 최대 5000 이고 범위를 벗어나면 거절합니다.", example = "500")
            @RequestParam(defaultValue = "500") int batchSize) {
        return migrationService.createRun(mode, description, batchSize);
    }

    @Operation(summary = "이관 작업 목록", description = "이관 작업을 작업 번호가 큰 것부터 돌려줍니다. 작업 종류와 상관없이 모두 보여 줍니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "이관 작업 목록을 돌려줍니다. 작업이 없으면 빈 배열입니다."),
            @ApiResponse(responseCode = "400", description = "C001 limit 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/runs")
    public List<MigrationRunRow> runs(
            @Parameter(description = "가져올 최대 건수입니다. 기본값 20, 최소 1, 최대 200 이고 범위를 벗어나면 가까운 끝값으로 맞춥니다.", example = "20")
            @RequestParam(defaultValue = "20") int limit) {
        return migrationService.runs(limit);
    }

    @Operation(summary = "이관 작업 상세", description = "이관 작업 한 건의 상태, 체크포인트, 누적 처리 건수, 마지막 실패 사유를 돌려줍니다. "
            + "백필이나 동기화가 실패했을 때 errorMessage 로 원인을 확인합니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "이관 작업 한 건을 돌려줍니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/runs/{runId}")
    public MigrationRunRow run(
            @Parameter(description = "이관 작업 번호입니다.", example = "1", required = true)
            @PathVariable long runId) {
        return migrationService.run(runId);
    }

    @Operation(summary = "이관 문제 목록", description = "사전 점검, 백필, 동기화, 대조에서 검증이 남긴 문제를 문제 번호 순서로 돌려줍니다. "
            + "심각도 ERROR 인 원본 행은 적재하지 않고, INFO 인 원본 행은 적재하면서 안내만 남깁니다. "
            + "문제 종류는 REQUIRED_MISSING 필수값 누락, INVALID_FORMAT 날짜나 상영 시간 형식 오류, DUPLICATE_SOURCE_KEY 같은 제목과 개봉일의 영화 중복, "
            + "DUPLICATE_EXTERNAL_ID 같은 TMDB TV 번호 중복, CODE_MAPPING_FAILED 국가나 상태 코드 대응 실패, EXTERNAL_ID_MISSING 외부 표준 번호 없음, "
            + "EPISODE_RANGE_INVALID 애니 화수 범위 해석 실패입니다. PERSON_NAME_ONLY 이름만 있는 인물은 테이블 설명에 정해져 있지만 지금 검증 프로시저는 남기지 않습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "문제 목록을 돌려줍니다. 문제가 없거나 severity 가 ERROR, INFO 가 아니면 빈 배열입니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId 나 limit 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/runs/{runId}/issues")
    public List<IssueRow> issues(
            @Parameter(description = "이관 작업 번호입니다.", example = "1", required = true)
            @PathVariable long runId,
            @Parameter(description = "심각도로 거릅니다. ERROR 는 적재 제외, INFO 는 적재하고 안내입니다. 소문자도 대문자로 바꿔 찾고, 비우면 모두 돌려줍니다.",
                    example = "ERROR", schema = @Schema(allowableValues = {"ERROR", "INFO"}))
            @RequestParam(required = false) String severity,
            @Parameter(description = "가져올 최대 건수입니다. 기본값 200, 최소 1, 최대 1000 이고 범위를 벗어나면 가까운 끝값으로 맞춥니다.", example = "200")
            @RequestParam(defaultValue = "200") int limit) {
        return migrationService.issues(runId, severity, limit);
    }

    @Operation(summary = "이관 문제 요약", description = "한 이관 작업의 문제를 원본 테이블, 문제 종류, 심각도별로 묶어 건수를 돌려줍니다. "
            + "원본 테이블, 심각도, 문제 종류 순서로 정렬합니다. 문제 종류 값은 이관 문제 목록과 같습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "문제 요약을 돌려줍니다. 문제가 없으면 빈 배열입니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/runs/{runId}/issues/summary")
    public List<IssueSummaryRow> issueSummary(
            @Parameter(description = "이관 작업 번호입니다.", example = "1", required = true)
            @PathVariable long runId) {
        return migrationService.issueSummary(runId);
    }

    @Operation(summary = "사전 점검", description = "적재하기 전에 레거시 세 테이블 전체를 sp_validate_legacy_migration 으로 한 번 검사합니다. "
            + "필수값 누락, 형식 오류, 중복, 코드 대응 실패, 외부 번호 없음을 찾아 문제 목록에 남기고, 오류 건수와 안내 건수를 작업의 errorCount, infoCount 에 적습니다. "
            + "새 작품 테이블에는 아무것도 적재하지 않고 작업 상태도 바꾸지 않습니다. 같은 작업으로 다시 부르면 이전 결과를 지우고 새로 검사합니다. "
            + "이 작업으로 처음 백필을 시작하면 사전 점검 건수는 0부터 다시 셉니다. "
            + "BACKFILL 작업에서만 됩니다. 필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "검사한 오류 건수와 안내 건수를 돌려줍니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "M002 BACKFILL 작업이 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "M003 검사 프로시저가 데이터베이스 오류로 실패하면 납니다. detail 에 사전 검증 단계와 원인이 들어갑니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/runs/{runId}/precheck")
    public PrecheckResult precheck(
            @Parameter(description = "BACKFILL 이관 작업 번호입니다.", example = "1", required = true)
            @PathVariable long runId) {
        return migrationService.precheck(runId);
    }

    @Operation(summary = "백필 실행", description = "BACKFILL 작업으로 레거시 원본 행을 묶음 단위로 새 작품 구조에 적재합니다. "
            + "묶음마다 sp_backfill_legacy_chunk 를 한 번 부르고, 이 프로시저는 체크포인트 다음 원본 행을 테이블마다 batchSize 개씩 꺼내 sp_validate_legacy_keys 로 검증한 뒤 "
            + "동기화와 같은 sp_upsert_legacy_keys 로 적재하고 체크포인트를 옮깁니다. ERROR 행은 건너뜁니다. 묶음마다 커밋하고 묶음 사이에는 pauseMs 만큼 쉽니다. "
            + "상태 변화: CREATED 나 FAILED 작업은 RUNNING 이 되고 실행 횟수가 하나 늘어납니다. 남은 원본 행이 없으면 오류 건수가 있으면 COMPLETED_WITH_ISSUES, 없으면 COMPLETED 로 끝납니다. "
            + "maxChunks 만큼 처리하고 아직 남았으면 done 이 false 이니 다시 부르면 체크포인트에서 이어 갑니다. "
            + "묶음이 실패하면 그 묶음만 되돌리고 작업을 FAILED 로 남기며 errorMessage 에 사유를 적습니다. 다시 부르면 체크포인트에서 이어 가고, 이미 적재한 행은 업서트라 중복되지 않습니다. "
            + "BACKFILL 작업에서만 됩니다. 필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "이번 호출에서 처리한 묶음 수, 작품 수, 오류 건수, 끝났는지 여부를 돌려줍니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId, maxChunks, pauseMs 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "M002 BACKFILL 작업이 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "M003 묶음 처리 중 데이터베이스 오류가 나면 납니다. 작업은 FAILED 가 되고, 원인을 확인한 뒤 다시 부르면 체크포인트에서 이어 갑니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/runs/{runId}/backfill")
    public BackfillResult backfill(
            @Parameter(description = "BACKFILL 이관 작업 번호입니다.", example = "1", required = true)
            @PathVariable long runId,
            @Parameter(description = "이번 호출에서 처리할 최대 묶음 수입니다. 기본값 20, 최소 1, 최대 1000 이고 범위를 벗어나면 가까운 끝값으로 맞춥니다.", example = "20")
            @RequestParam(defaultValue = "20") int maxChunks,
            @Parameter(description = "묶음 사이에 쉬는 시간이며 단위는 밀리초입니다. 기본값 100, 최소 0, 최대 10000 이고 범위를 벗어나면 가까운 끝값으로 맞춥니다.", example = "100")
            @RequestParam(defaultValue = "100") long pauseMs) {
        return migrationService.backfill(runId, Math.max(1, Math.min(1000, maxChunks)), Math.max(0, Math.min(10_000, pauseMs)));
    }

    @Operation(summary = "변경분 동기화 한 묶음", description = "SYNC 작업으로 레거시 화면에서 생긴 등록, 수정, 삭제 기록 가운데 아직 반영하지 않은 것을 기록 순서대로 batchSize 개까지 한 번 반영합니다. "
            + "sp_sync_legacy_changes 를 부르고, 원본 행이 남아 있는 키는 백필과 같은 sp_validate_legacy_keys 와 sp_upsert_legacy_keys 로 검증하고 적재합니다. "
            + "원본 행이 없어진 키는 새 작품 상태를 DELETED 로 바꿉니다. 같은 키가 여러 번 바뀌었어도 지금 원본 상태 하나로 반영합니다. "
            + "처리한 변경 기록에는 이 작업 번호를 적어 다시 집지 않습니다. 동시에 여러 호출이 돌아도 이미 잡힌 기록은 건너뛰어 겹치지 않습니다. "
            + "상태 변화: 작업은 RUNNING 이 되고 성공해도 RUNNING 으로 남으며, CREATED 나 FAILED 에서 시작하면 실행 횟수가 하나 늘어납니다. "
            + "실패하면 이번 묶음을 되돌리고 작업을 FAILED 로 남기며, 다음 호출에서 같은 변경을 다시 집습니다. "
            + "SYNC 작업에서만 됩니다. 필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "이번 묶음에서 반영한 변경 수, 적재한 작품 수, DELETED 로 바꾼 작품 수, 오류로 건너뛴 행 수를 돌려줍니다. 변경이 없으면 모두 0입니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId 나 batchSize 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "M002 SYNC 작업이 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "M003 동기화 중 데이터베이스 오류가 나면 납니다. 작업은 FAILED 가 되고 다시 부르면 같은 변경부터 다시 반영합니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/runs/{runId}/sync")
    public SyncResult sync(
            @Parameter(description = "SYNC 이관 작업 번호입니다.", example = "2", required = true)
            @PathVariable long runId,
            @Parameter(description = "한 번에 꺼낼 변경 기록 수입니다. 기본값 500, 최소 1, 최대 5000 이고 범위를 벗어나면 가까운 끝값으로 맞춥니다.", example = "500")
            @RequestParam(defaultValue = "500") int batchSize) {
        return migrationService.sync(runId, batchSize);
    }

    @Operation(summary = "원본과 신규 대조", description = "VERIFY 작업으로 sp_verify_legacy_migration 을 불러 레거시 원본과 새 작품을 원본 테이블별로 대조합니다. "
            + "먼저 지금 원본 상태로 전체를 다시 검증해 ERROR 가 아닌 행만 적재 대상으로 봅니다. "
            + "그 다음 원제, 개봉일, 상영 시간, 상태로 만든 내용 지문을 비교해 누락, 불일치, 고아 건수를 셉니다. 고아는 원본에는 없는데 새 작품에 DELETED 가 아닌 채 남은 건입니다. "
            + "작품 데이터는 바꾸지 않고 대조 결과와 문제 목록만 남깁니다. "
            + "상태 변화: 작업은 RUNNING 이 되었다가 세 건수가 모두 0이면 COMPLETED, 하나라도 있으면 COMPLETED_WITH_ISSUES 로 끝나고 errorCount, infoCount 가 이번 검증 건수로 바뀝니다. "
            + "읽기 원천을 NEW 로 바꾸려면 끝난 지 120분 안의 최근 대조가 0/0/0 이어야 합니다. "
            + "VERIFY 작업에서만 됩니다. 필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "누락, 불일치, 고아 합계와 원본 테이블별 대조 결과, 깨끗한지 여부를 돌려줍니다. 차이가 있어도 200 입니다."),
            @ApiResponse(responseCode = "400", description = "C001 runId 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "M001 runId 에 해당하는 이관 작업이 없으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "M002 VERIFY 작업이 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "M003 대조 중 데이터베이스 오류가 나면 납니다. 대조 프로시저는 실패 처리를 따로 하지 않아 작업이 RUNNING 으로 남을 수 있으니 새 VERIFY 작업으로 다시 대조합니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/runs/{runId}/verify")
    public VerifyResult verify(
            @Parameter(description = "VERIFY 이관 작업 번호입니다.", example = "3", required = true)
            @PathVariable long runId) {
        return migrationService.verify(runId);
    }

    @Operation(summary = "읽기 원천 조회", description = "작품 읽기 주소가 지금 어느 쪽을 읽는지 돌려줍니다. LEGACY 는 레거시 테이블, NEW 는 새 작품 구조입니다. "
            + "LEGACY 인 동안 새 작품 목록 주소는 M005 오류로 닫혀 있습니다. "
            + "값은 서버 메모리에 있어 서버를 다시 띄우면 설정값 app.read-source 로 돌아가고, 기본값은 LEGACY 입니다. 서버가 여러 대면 서버마다 따로 갖습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "readSource 키 하나만 있는 객체를 돌려줍니다. 값은 LEGACY 또는 NEW 입니다. 예: {\"readSource\":\"LEGACY\"}"),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/read-source")
    public Map<String, ReadSource> readSource() {
        return Map.of("readSource", readSourceSwitch.current());
    }

    @Operation(summary = "읽기 원천 바꾸기", description = "작품 읽기 주소가 읽을 쪽을 LEGACY 나 NEW 로 바꿉니다. "
            + "NEW 로 바꾸려면 끝난 VERIFY 작업 가운데 가장 최근 것이 있어야 하고, 끝난 지 120분 이내여야 하며, 누락, 불일치, 고아 합계가 모두 0이어야 합니다. "
            + "하나라도 어긋나면 바꾸지 않고 M004 로 거절합니다. LEGACY 로 되돌리기는 조건 없이 바로 됩니다. "
            + "바뀐 값은 서버 메모리에만 있어 서버를 다시 띄우면 설정값으로 돌아가고, 감사 기록이나 알림은 남기지 않습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 같은 값으로 다시 보내도 결과는 같습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "바뀐 읽기 원천을 readSource 키 하나만 있는 객체로 돌려줍니다. 예: {\"readSource\":\"NEW\"}"),
            @ApiResponse(responseCode = "400", description = "C001 target 이 없거나 LEGACY, NEW 가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "M004 NEW 로 바꾸려는데 끝난 대조 기록이 없거나, 최근 대조가 120분보다 오래되었거나, 누락, 불일치, 고아가 하나라도 있으면 납니다. detail 에 이유가 들어갑니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 최근 대조 기록 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/read-source")
    public Map<String, ReadSource> switchReadSource(
            @Parameter(description = "바꿀 읽기 원천입니다. LEGACY 는 레거시 테이블, NEW 는 새 작품 구조입니다.", example = "NEW", required = true,
                    schema = @Schema(allowableValues = {"LEGACY", "NEW"}))
            @RequestParam ReadSource target) {
        return Map.of("readSource", readSourceSwitch.switchTo(target));
    }
}
