package com.sleekydz86.aibackoffice.governance.presentation

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.governance.application.AuditExportView
import com.sleekydz86.aibackoffice.governance.application.AuditLogService
import com.sleekydz86.aibackoffice.governance.application.AuditLogView
import com.sleekydz86.aibackoffice.governance.application.AutomationCandidateView
import com.sleekydz86.aibackoffice.governance.domain.AuditLogFilter
import com.sleekydz86.aibackoffice.common.Zones
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.Parameters
import io.swagger.v3.oas.annotations.enums.ParameterIn
import io.swagger.v3.oas.annotations.headers.Header
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import java.time.OffsetDateTime
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "감사 기록",
    description = "모든 서비스가 남긴 감사 기록을 조건으로 찾고, CSV 파일로 내보내고, 사람이 되풀이하는 작업을 자동화 후보로 모아 봅니다. " +
        "모든 주소에 audit:read 권한이 필요합니다.",
)
@RestController
@RequestMapping("/api/governance")
class AuditController(private val auditLogService: AuditLogService) {

    @Operation(
        summary = "감사 기록 검색",
        description = "감사 기록을 조건에 맞게 찾아 일어난 시각 순서로 돌려줍니다. 기본은 최근 기록부터입니다. audit:read 권한이 필요합니다. " +
            "모든 조건은 비워도 되고, 준 조건은 모두 함께 만족해야 합니다. 글자 조건은 앞뒤 공백을 뺀 뒤 정확히 같은 값만 찾고, 빈 글자는 조건이 없는 것으로 봅니다. " +
            "시각 조건 from 은 그 시각을 포함하고 to 는 그 시각을 빼며, 서울 시간으로 바꾸어 비교합니다. 전체 건수는 응답 머리글 x-total-count 에 담깁니다. 조회만 하므로 감사 기록이 새로 남지 않습니다.",
    )
    @Parameters(
        Parameter(
            name = "_start",
            `in` = ParameterIn.QUERY,
            description = "몇 번째 건부터 줄지 정하는 시작 위치입니다. 0부터 셉니다. 기본값은 0 입니다.",
            example = "0",
            schema = Schema(type = "integer", defaultValue = "0", minimum = "0"),
        ),
        Parameter(
            name = "_end",
            `in` = ParameterIn.QUERY,
            description = "끝 위치입니다. 이 위치는 빼고 줍니다. 한 번에 1건부터 100건까지 주며 기본값은 20 입니다.",
            example = "20",
            schema = Schema(type = "integer", defaultValue = "20"),
        ),
        Parameter(
            name = "_order",
            `in` = ParameterIn.QUERY,
            description = "정렬 방향입니다. asc 면 오래된 기록부터, 그 밖의 값이나 빈 값이면 최근 기록부터 줍니다. 정렬 기준은 항상 일어난 시각입니다.",
            example = "desc",
            schema = Schema(type = "string", allowableValues = ["asc", "desc"], defaultValue = "desc"),
        ),
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "감사 기록 목록을 돌려줍니다.",
            headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 건수입니다.", schema = Schema(type = "integer"))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED actorType, result 가 정해진 값이 아니거나, from, to 가 시간대가 붙은 날짜 시각 형식이 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED audit:read 권한이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/audit-logs")
    @PreAuthorize("@ss.hasPermission('audit:read')")
    fun auditLogs(
        @Parameter(description = "행동한 쪽의 종류입니다. HUMAN 은 사람, AGENT 는 에이전트, SYSTEM 은 서버의 자동 작업입니다. 비우면 모두 찾습니다.", example = "HUMAN")
        @RequestParam(required = false) actorType: ActorType?,
        @Parameter(description = "행동한 쪽의 번호입니다. 사람이면 사용자 번호입니다. 정확히 같은 값만 찾습니다.", example = "7")
        @RequestParam(required = false) actorId: String?,
        @Parameter(description = "한 일의 이름입니다. 정확히 같은 값만 찾습니다.", example = "approval.approve")
        @RequestParam(required = false) action: String?,
        @Parameter(description = "대상 종류입니다. 정확히 같은 값만 찾습니다.", example = "approval_request")
        @RequestParam(required = false) resourceType: String?,
        @Parameter(description = "대상 번호입니다. 정확히 같은 값만 찾습니다.", example = "42")
        @RequestParam(required = false) resourceId: String?,
        @Parameter(description = "결과입니다. SUCCESS 는 성공, DENIED 는 거절됨, PENDING 은 승인 대기, FAILED 는 실패입니다. 비우면 모두 찾습니다.", example = "SUCCESS")
        @RequestParam(required = false) result: AuditResult?,
        @Parameter(description = "요청 추적 번호입니다. 정확히 같은 값만 찾습니다.", example = "3f9a1c2b7d4e4f0a9b8c6d5e4f3a2b1c")
        @RequestParam(required = false) traceId: String?,
        @Parameter(description = "이 시각부터 일어난 기록을 찾습니다. 이 시각을 포함합니다. 시간대가 붙은 날짜 시각 형식입니다.", example = "2026-12-01T00:00:00+09:00")
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) from: OffsetDateTime?,
        @Parameter(description = "이 시각 전까지 일어난 기록을 찾습니다. 이 시각은 뺍니다. 시간대가 붙은 날짜 시각 형식입니다.", example = "2026-12-03T00:00:00+09:00")
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) to: OffsetDateTime?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<AuditLogView>> {
        val filter = filter(actorType, actorId, action, resourceType, resourceId, result, traceId, from, to)
        val page = auditLogService.search(SecurityFrameworkUtils.loginUser(), filter, query)
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "감사 기록 CSV 내보내기",
        description = "검색과 같은 조건으로 감사 기록을 CSV 파일로 만들어 파일 저장소에 올리고, 내려받는 임시 주소를 돌려줍니다. audit:read 권한이 필요합니다. 조건은 요청 본문이 아니라 쿼리 파라미터로 줍니다. " +
            "최근 기록부터 최대 10000건을 담고, 조건에 맞는 기록이 더 많으면 truncated 가 true 가 됩니다. " +
            "파일은 엑셀에서 한글이 깨지지 않도록 UTF-8 바이트 순서 표시를 붙이고, 첫 줄은 id, created_at, trace_id, actor_type, actor_id, on_behalf_of, service, action, resource_type, resource_id, result, reason, approval_id, before_value, after_value 순서의 머리줄입니다. " +
            "엑셀이 값을 수식으로 실행하지 않도록 = + - @ 탭 줄바꿈으로 시작하는 칸 앞에는 작은따옴표를 붙입니다. 쉼표, 큰따옴표, 줄바꿈이 든 칸은 큰따옴표로 감쌉니다. " +
            "파일 이름은 audit-logs-연월일-시분초.csv 이고 저장소의 exports/audit 아래에 저장됩니다. 내려받기 주소는 기본 10분 뒤 만료됩니다. " +
            "파일 저장소 설정 FILE_BUCKET 이 비어 있으면 SERVICE_NOT_CONFIGURED 로 거절합니다. 내보낸 건수와 조건을 담아 audit.export 감사 기록을 남깁니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "만든 파일 이름, 담은 건수, 잘림 여부, 내려받기 주소와 만료 시각을 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED actorType, result 가 정해진 값이 아니거나, from, to 가 시간대가 붙은 날짜 시각 형식이 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED audit:read 권한이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "500",
            description = "INTERNAL_ERROR 파일 저장소에 올리거나 내려받기 주소를 만들다 실패하면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "503",
            description = "SERVICE_NOT_CONFIGURED 파일 저장소 설정 FILE_BUCKET 이 비어 있으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/audit-logs/export")
    @PreAuthorize("@ss.hasPermission('audit:read')")
    fun export(
        @Parameter(description = "행동한 쪽의 종류입니다. HUMAN 은 사람, AGENT 는 에이전트, SYSTEM 은 서버의 자동 작업입니다. 비우면 모두 담습니다.", example = "HUMAN")
        @RequestParam(required = false) actorType: ActorType?,
        @Parameter(description = "행동한 쪽의 번호입니다. 사람이면 사용자 번호입니다. 정확히 같은 값만 담습니다.", example = "7")
        @RequestParam(required = false) actorId: String?,
        @Parameter(description = "한 일의 이름입니다. 정확히 같은 값만 담습니다.", example = "approval.approve")
        @RequestParam(required = false) action: String?,
        @Parameter(description = "대상 종류입니다. 정확히 같은 값만 담습니다.", example = "approval_request")
        @RequestParam(required = false) resourceType: String?,
        @Parameter(description = "대상 번호입니다. 정확히 같은 값만 담습니다.", example = "42")
        @RequestParam(required = false) resourceId: String?,
        @Parameter(description = "결과입니다. SUCCESS 는 성공, DENIED 는 거절됨, PENDING 은 승인 대기, FAILED 는 실패입니다. 비우면 모두 담습니다.", example = "SUCCESS")
        @RequestParam(required = false) result: AuditResult?,
        @Parameter(description = "요청 추적 번호입니다. 정확히 같은 값만 담습니다.", example = "3f9a1c2b7d4e4f0a9b8c6d5e4f3a2b1c")
        @RequestParam(required = false) traceId: String?,
        @Parameter(description = "이 시각부터 일어난 기록을 담습니다. 이 시각을 포함합니다. 시간대가 붙은 날짜 시각 형식입니다.", example = "2026-12-01T00:00:00+09:00")
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) from: OffsetDateTime?,
        @Parameter(description = "이 시각 전까지 일어난 기록을 담습니다. 이 시각은 뺍니다. 시간대가 붙은 날짜 시각 형식입니다.", example = "2026-12-03T00:00:00+09:00")
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) to: OffsetDateTime?,
    ): AuditExportView = auditLogService.export(
        SecurityFrameworkUtils.loginUser(),
        filter(actorType, actorId, action, resourceType, resourceId, result, traceId, from, to),
    )

    @Operation(
        summary = "자동화 후보 조회",
        description = "최근 며칠 동안의 감사 기록을 작업 이름별로 모아 자동화를 검토해 볼 만한 작업을 돌려줍니다. audit:read 권한이 필요합니다. " +
            "두 묶음을 이어 붙여 줍니다. 먼저 REPEATED_WORK 묶음은 사람이 직접 해서 성공한 기록을 작업별로 세어 많은 순서, 같으면 작업 이름 순서로 최대 limit 개를 줍니다. " +
            "그다음 CONSISTENCY 묶음은 서버의 매일 점검이 찾은 상태 어긋남, 곧 consistency. 으로 시작하는 기록을 같은 방법으로 세어 최대 limit 개를 줍니다. 그래서 전체는 최대 limit 의 두 배입니다. " +
            "각 줄에는 건수, 서로 다른 행동 주체 수, 마지막 시각, 검토를 권하는 안내 문장이 들어 있습니다. 조회만 하므로 상태가 바뀌지 않습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "자동화 후보 목록을 돌려줍니다. 기간 안에 기록이 없으면 빈 목록입니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED days 가 1부터 30 밖이거나, limit 이 1부터 50 밖이거나, 숫자가 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED audit:read 권한이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/automation-candidates")
    @PreAuthorize("@ss.hasPermission('audit:read')")
    fun automationCandidates(
        @Parameter(
            description = "지금부터 며칠 전까지의 기록을 볼지 정합니다. 1부터 30까지이며 기본값은 7 입니다.",
            example = "7",
            schema = Schema(type = "integer", defaultValue = "7", minimum = "1", maximum = "30"),
        )
        @RequestParam(defaultValue = "7") days: Int,
        @Parameter(
            description = "묶음마다 줄 최대 개수입니다. 1부터 50까지이며 기본값은 10 입니다.",
            example = "10",
            schema = Schema(type = "integer", defaultValue = "10", minimum = "1", maximum = "50"),
        )
        @RequestParam(defaultValue = "10") limit: Int,
    ): List<AutomationCandidateView> = auditLogService.automationCandidates(SecurityFrameworkUtils.loginUser(), days, limit)

    private fun filter(
        actorType: ActorType?,
        actorId: String?,
        action: String?,
        resourceType: String?,
        resourceId: String?,
        result: AuditResult?,
        traceId: String?,
        from: OffsetDateTime?,
        to: OffsetDateTime?,
    ) = AuditLogFilter(
        actorType = actorType,
        actorId = actorId?.trim()?.takeIf { it.isNotEmpty() },
        action = action?.trim()?.takeIf { it.isNotEmpty() },
        resourceType = resourceType?.trim()?.takeIf { it.isNotEmpty() },
        resourceId = resourceId?.trim()?.takeIf { it.isNotEmpty() },
        result = result,
        traceId = traceId?.trim()?.takeIf { it.isNotEmpty() },
        from = from?.atZoneSameInstant(Zones.SEOUL)?.toLocalDateTime(),
        to = to?.atZoneSameInstant(Zones.SEOUL)?.toLocalDateTime(),
    )
}
