package com.sleekydz86.contentmeta.operation.presentation;

import com.sleekydz86.contentmeta.global.config.OpenApiConfig;
import com.sleekydz86.contentmeta.global.error.ApiError;
import com.sleekydz86.contentmeta.operation.application.BatchJob;
import com.sleekydz86.contentmeta.operation.application.BatchOutcome;
import com.sleekydz86.contentmeta.operation.application.OperationService;
import com.sleekydz86.contentmeta.operation.application.QualityReport;
import com.sleekydz86.contentmeta.operation.infrastructure.BatchRunRow;
import com.sleekydz86.contentmeta.operation.infrastructure.SlaFreshnessRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "운영 배치", description = "정기 배치인 레거시 변경분 동기화, 원본과 신규 대조, 데이터 품질 점검을 손으로 한 번 돌리고, 배치 실행 기록과 허용 시간 기준 점검 결과를 봅니다. "
        + "배치 작업은 LEGACY_SYNC, LEGACY_VERIFY, QUALITY_CHECK 세 가지이고, 같은 작업이 이미 실행 중이면 겹쳐 돌지 않고 건너뜁니다. "
        + "실행 기록의 실행한 곳에는 서버 이름이 들어가며 작업자 이름 머리글 X-Worker 는 읽지 않습니다. 모든 주소는 X-Admin-Token 머리글이 필요합니다.")
@SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
@RestController
@RequestMapping("/api/admin/operation")
public class OperationController {

    private final OperationService operationService;

    public OperationController(OperationService operationService) {
        this.operationService = operationService;
    }

    @Operation(summary = "변경분 동기화 배치 실행", description = "LEGACY_SYNC 배치를 지금 한 번 돌립니다. 정기 배치 설정이 꺼져 있어도 이 주소로는 돌아갑니다. "
            + "가장 최근 SYNC 이관 작업을 쓰고, 없으면 설명이 상시 동기화인 SYNC 작업을 새로 만듭니다. "
            + "설정값 app.batch.sync-batch-size 만큼씩, 기본값 500개씩 변경분을 반영하고 한 번에 꺼낸 변경 수가 그보다 적어질 때까지 되풀이합니다. 반영은 백필과 같은 sp_upsert_legacy_keys 로 합니다. "
            + "시작할 때 batch_job_run 에 RUNNING 기록을 남기고, 끝나면 SUCCESS 나 FAILED 와 처리 건수를 적고, 한 번 실행 허용 시간 1분을 넘겼는지 판정합니다. "
            + "같은 작업이 이미 RUNNING 이면 돌리지 않고 skipped 가 true 인 결과를 돌려줍니다. 허용 시간의 3배를 넘긴 RUNNING 기록은 멈춘 것으로 보고 FAILED 로 정리한 뒤 시작합니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 멱등 키 머리글은 없습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "배치 실행 결과를 돌려줍니다. 동기화 중 오류가 나도 200 이고 success 가 false, message 에 사유가 들어갑니다. 건너뛰면 skipped 가 true 이고 jobRunId 는 비어 있습니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 배치 실행 기록을 시작하거나 마감하는 데이터베이스 호출이 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/sync")
    public BatchOutcome sync() {
        return operationService.syncLegacyChanges();
    }

    @Operation(summary = "대조 배치 실행", description = "LEGACY_VERIFY 배치를 지금 한 번 돌립니다. 정기 배치 설정이 꺼져 있어도 이 주소로는 돌아갑니다. "
            + "설명이 정기 대조와 배치 실행 번호인 VERIFY 이관 작업을 새로 만들고 원본과 신규를 대조합니다. "
            + "처리 건수 processed 에는 누락, 불일치, 고아 건수의 합이 들어가며, 차이가 있어도 배치는 SUCCESS 로 끝나니 processed 가 0인지 봐야 합니다. "
            + "이 대조 결과가 0/0/0 이고 120분 안이면 읽기 원천을 NEW 로 바꿀 수 있습니다. "
            + "시작과 마감 기록, 한 번 실행 허용 시간 10분 판정, 이미 실행 중일 때 건너뛰기는 변경분 동기화 배치와 같습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 부를 때마다 VERIFY 이관 작업이 하나씩 생깁니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "배치 실행 결과를 돌려줍니다. 대조 중 오류가 나도 200 이고 success 가 false, message 에 사유가 들어갑니다. 건너뛰면 skipped 가 true 입니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 배치 실행 기록을 시작하거나 마감하는 데이터베이스 호출이 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/verify")
    public BatchOutcome verify() {
        return operationService.verify();
    }

    @Operation(summary = "데이터 품질 점검 실행", description = "QUALITY_CHECK 배치를 지금 한 번 돌립니다. 정기 배치 설정이 꺼져 있어도 이 주소로는 돌아갑니다. "
            + "sp_run_quality_checks 가 사용 중인 품질 규칙 DQ001 부터 DQ009 까지를 모두 검사해 규칙마다 위반 건수와 예시 키를 남깁니다. "
            + "규칙은 DQ001 IMDB 번호 형식, DQ002 TMDB와 KOBIS 번호 형식, DQ003 외부 번호 없는 작품, DQ004 한국어 현지화 누락, DQ005 시즌 없는 시리즈, "
            + "DQ006 에피소드 번호 빠짐, DQ007 이름만 있는 인물, DQ008 출연진 없는 영화, DQ009 10분 넘게 반영되지 않은 레거시 변경입니다. "
            + "위반 건수가 규칙의 허용 건수보다 크면 FAIL, 아니면 PASS 입니다. FAIL 규칙이 있어도 배치는 SUCCESS 로 끝나고 failedRules 에 그 수가 들어갑니다. "
            + "작품 데이터는 바꾸지 않습니다. 시작과 마감 기록, 한 번 실행 허용 시간 30분 판정, 이미 실행 중일 때 건너뛰기는 변경분 동기화 배치와 같습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "배치 실행 결과, FAIL 규칙 수, 규칙별 점검 결과를 돌려줍니다. 건너뛰면 rules 는 빈 배열입니다. 점검 중 오류가 나도 200 이고 outcome 의 success 가 false 입니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 배치 실행 기록을 시작하거나 마감하거나 점검 결과를 읽는 데이터베이스 호출이 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/quality-checks")
    public QualityReport qualityChecks() {
        return operationService.qualityCheck();
    }

    @Operation(summary = "배치 실행 기록 목록", description = "batch_job_run 에 남은 배치 실행 기록을 실행 번호가 큰 것부터 돌려줍니다. 정기 배치와 이 묶음의 주소로 돌린 실행이 모두 들어 있습니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "배치 실행 기록 목록을 돌려줍니다. 기록이 없으면 빈 배열입니다."),
            @ApiResponse(responseCode = "400", description = "C001 job 이 LEGACY_SYNC, LEGACY_VERIFY, QUALITY_CHECK 가 아니거나 limit 가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/batch-runs")
    public List<BatchRunRow> batchRuns(
            @Parameter(description = "배치 작업으로 거릅니다. LEGACY_SYNC 는 레거시 변경분 동기화, LEGACY_VERIFY 는 원본과 신규 대조, QUALITY_CHECK 는 데이터 품질 점검입니다. 비우면 모두 돌려줍니다.",
                    example = "LEGACY_SYNC", schema = @Schema(allowableValues = {"LEGACY_SYNC", "LEGACY_VERIFY", "QUALITY_CHECK"}))
            @RequestParam(required = false) BatchJob job,
            @Parameter(description = "가져올 최대 건수입니다. 기본값 50, 최소 1, 최대 200 이고 범위를 벗어나면 가까운 끝값으로 맞춥니다.", example = "50")
            @RequestParam(defaultValue = "50") int limit) {
        return operationService.batchRuns(job, limit);
    }

    @Operation(summary = "배치 신선도 점검", description = "sp_check_sla_freshness 로 사용 중인 배치 작업마다 마지막 성공 시각, 최근 하루 실패 수와 허용 시간 초과 수, 신선도 판정을 돌려줍니다. "
            + "마지막 성공이 없거나 작업별 허용 간격보다 오래되면 STALE, 아니면 OK 입니다. 허용 간격은 LEGACY_SYNC 10분, LEGACY_VERIFY 90분, QUALITY_CHECK 1500분입니다. "
            + "필요한 권한: X-Admin-Token 머리글에 운영 토큰이 있어야 합니다. 데이터는 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "배치 작업별 신선도 점검 결과를 돌려줍니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 비어 있으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 데이터베이스 조회에 실패하면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/sla")
    public List<SlaFreshnessRow> sla() {
        return operationService.slaFreshness();
    }
}
