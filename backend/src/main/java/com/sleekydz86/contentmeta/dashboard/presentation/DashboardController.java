package com.sleekydz86.contentmeta.dashboard.presentation;

import com.sleekydz86.contentmeta.dashboard.application.CatalogStatistics;
import com.sleekydz86.contentmeta.dashboard.application.DashboardOverview;
import com.sleekydz86.contentmeta.dashboard.application.DashboardService;
import com.sleekydz86.contentmeta.dashboard.application.QualityDetail;
import com.sleekydz86.contentmeta.dashboard.application.VerifyDetail;
import com.sleekydz86.contentmeta.dashboard.infrastructure.BatchTrendRow;
import com.sleekydz86.contentmeta.global.config.OpenApiConfig;
import com.sleekydz86.contentmeta.global.error.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "운영 대시보드", description = "이관 진행 현황, 작품 통계, 배치 실행 추이, 최근 대조 결과, 최근 품질 점검 결과를 보여 주는 운영 주소입니다. X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 읽기 원천과 상관없이 부를 수 있습니다. 모두 읽기만 하고 데이터를 바꾸지 않습니다.")
@SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
@RestController
@RequestMapping("/api/admin/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(
            summary = "대시보드 요약",
            description = "지금 읽기 원천, 새 메타와 원본 테이블 건수, 아직 반영하지 않은 원본 변경 건수, 최근 대조 결과, 읽기 원천을 NEW로 바꿀 수 있는지, 최근 품질 점검 요약, 배치별 처리 기한 상태를 한 번에 돌려줍니다. 운영 대시보드 첫 화면에서 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. "
                    + "readSwitchAllowed는 최근 대조가 있고, 120분 안에 돌았고, 누락과 불일치와 고아가 모두 0건일 때만 true입니다. "
                    + "대조 기록이 없으면 latestVerify가, 품질 점검 기록이 없으면 latestQuality가 비어 있습니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "대시보드 요약입니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/overview")
    public DashboardOverview overview() {
        return dashboardService.overview();
    }

    @Operation(
            summary = "작품 통계",
            description = "새 메타 작품을 유형별, 장르별, 공개 연도별, 상태별, 외부 ID 제공처별, 현지화 언어별로 센 값과 가장 최근 이관 작업의 문제 유형별 건수를 돌려줍니다. 대시보드 그래프에서 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. "
                    + "상태별 건수와 현지화 언어별 건수, 제공처별 건수는 삭제된 상태 DELETED 작품도 셉니다. 나머지는 DELETED 작품을 빼고 셉니다. "
                    + "장르별은 많은 순서로 상위 20개만 돌려주고, 제공처별은 다섯 제공처를 0건이어도 모두 돌려줍니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "작품 통계입니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/statistics")
    public CatalogStatistics statistics() {
        return dashboardService.statistics();
    }

    @Operation(
            summary = "배치 실행 추이",
            description = "최근 며칠 동안의 배치 실행 기록을 날짜와 배치 이름별로 묶어 성공, 실패, 처리 기한 넘김 건수와 평균 걸린 시간을 돌려줍니다. 대시보드의 배치 추이 그래프에서 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. "
                    + "오늘을 포함해 days일 전까지 시작한 실행을 셉니다. 실행이 없던 날은 목록에 나오지 않습니다. 날짜, 배치 이름 순서로 정렬합니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "날짜와 배치 이름별 실행 추이 목록입니다. 기록이 없으면 빈 목록입니다."),
            @ApiResponse(responseCode = "400", description = "C001 INVALID_INPUT days가 숫자가 아니면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/batch-trend")
    public List<BatchTrendRow> batchTrend(
            @Parameter(description = "오늘을 포함해 돌아볼 날 수입니다. 기본값은 7, 최소 1, 최대 90이고 범위를 넘으면 가장 가까운 끝값으로 맞춥니다.", example = "7")
            @RequestParam(defaultValue = "7") int days) {
        return dashboardService.batchTrend(days);
    }

    @Operation(
            summary = "최근 대조 결과",
            description = "가장 최근 원본과 새 메타 대조 작업의 요약과 테이블별 대조 결과를 돌려줍니다. 읽기 원천을 NEW로 바꾸기 전에 누락, 불일치, 고아가 0건인지 확인할 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. 대조 기록이 하나도 없으면 본문 없이 204를 돌려줍니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "최근 대조 결과입니다."),
            @ApiResponse(responseCode = "204", description = "대조 기록이 아직 없습니다. 응답 본문은 없습니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/verify/latest")
    public ResponseEntity<VerifyDetail> latestVerify() {
        return dashboardService.latestVerify().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(
            summary = "최근 품질 점검 결과",
            description = "가장 최근 데이터 품질 점검 실행의 규칙별 결과를 돌려줍니다. 품질 점검 화면에서 어떤 규칙이 실패했는지 볼 때 씁니다. "
                    + "X-Admin-Token 머리글에 운영 토큰이 있어야 하고, 서버에 운영 토큰이 비어 있으면 언제나 거절합니다. 품질 점검 기록이 하나도 없으면 본문 없이 204를 돌려줍니다. 데이터를 바꾸지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "최근 품질 점검 결과입니다."),
            @ApiResponse(responseCode = "204", description = "품질 점검 기록이 아직 없습니다. 응답 본문은 없습니다."),
            @ApiResponse(responseCode = "401", description = "C401 X-Admin-Token 머리글이 없거나 맞지 않거나, 서버에 운영 토큰이 설정되지 않았으면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "500", description = "C500 INTERNAL_ERROR 데이터베이스 오류처럼 예상하지 못한 오류가 나면 납니다.",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/quality/latest")
    public ResponseEntity<QualityDetail> latestQuality() {
        return dashboardService.latestQuality().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
