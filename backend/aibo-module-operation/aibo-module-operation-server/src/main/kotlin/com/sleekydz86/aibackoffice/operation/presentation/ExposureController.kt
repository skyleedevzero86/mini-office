package com.sleekydz86.aibackoffice.operation.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.operation.application.ExposureHideCommand
import com.sleekydz86.aibackoffice.operation.application.ExposureRestoreCommand
import com.sleekydz86.aibackoffice.operation.application.ExposureService
import com.sleekydz86.aibackoffice.operation.application.ExposureView
import com.sleekydz86.aibackoffice.operation.application.SummaryService
import com.sleekydz86.aibackoffice.operation.application.SummaryView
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
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "작품 노출",
    description = "작품을 서비스에 보여 줄지 숨길지 정하는 노출 상태를 보고 바꿉니다. 숨김과 숨김 해제는 승인을 거친 서비스 호출로만 실행됩니다. " +
        "운영 첫 화면에 쓰는 오늘 편성 수, 초안 수, 심각도별 미해결 이슈 수, 숨긴 작품 수 요약도 여기서 돌려줍니다.",
)
@RestController
@RequestMapping("/api/operation")
class ExposureController(
    private val exposureService: ExposureService,
    private val summaryService: SummaryService,
) {

    @Operation(
        summary = "노출 상태 목록 조회",
        description = "노출 상태가 한 번이라도 바뀐 적이 있는 작품의 노출 상태 목록을 나눠서 돌려줍니다. 한 번도 바뀌지 않은 작품은 목록에 나오지 않습니다. " +
            "숨긴 작품 관리 화면에서 씁니다. 필요한 권한은 issue:read 입니다. 담당 채널 제한은 없습니다. " +
            "전체 건수는 응답 머리글 x-total-count 로 알려 줍니다. 조회만 하므로 상태를 바꾸지 않습니다.",
    )
    @Parameters(
        value = [
            Parameter(
                name = "_start",
                `in` = ParameterIn.QUERY,
                description = "건너뛸 건수입니다. 0 부터 셉니다. 기본값은 0 이고 0 보다 작으면 0 으로 봅니다.",
                example = "0",
                schema = Schema(type = "integer", defaultValue = "0"),
            ),
            Parameter(
                name = "_end",
                `in` = ParameterIn.QUERY,
                description = "가져올 마지막 위치입니다. _end 에서 _start 를 뺀 값만큼 가져옵니다. 기본값은 20 이고, 한 번에 최소 1건, 최대 100건까지 가져옵니다.",
                example = "20",
                schema = Schema(type = "integer", defaultValue = "20"),
            ),
            Parameter(
                name = "_sort",
                `in` = ParameterIn.QUERY,
                description = "정렬 기준입니다. updatedAt, contentId 중 하나입니다. 주지 않거나 다른 값이면 updatedAt 으로 정렬합니다.",
                example = "updatedAt",
                schema = Schema(type = "string", allowableValues = ["updatedAt", "contentId"]),
            ),
            Parameter(
                name = "_order",
                `in` = ParameterIn.QUERY,
                description = "정렬 방향입니다. asc 면 오름차순이고, 그 밖의 값이거나 비우면 내림차순입니다.",
                example = "desc",
                schema = Schema(type = "string", allowableValues = ["asc", "desc"]),
            ),
        ],
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "노출 상태 목록을 돌려줍니다.",
                headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 건수입니다.", schema = Schema(type = "integer"))],
            ),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED exposed 가 true 나 false 가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:read 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/exposures")
    @PreAuthorize("@ss.hasPermission('issue:read')")
    fun exposures(
        @Parameter(description = "노출 여부로 거릅니다. true 면 보이는 작품, false 면 숨긴 작품만 봅니다. 비우면 모두 봅니다.", example = "false")
        @RequestParam(required = false) exposed: Boolean?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<ExposureView>> {
        val page = exposureService.exposures(SecurityFrameworkUtils.loginUser(), exposed, query)
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "작품 노출 상태 조회",
        description = "작품 한 건의 노출 상태를 돌려줍니다. 노출 상태가 한 번도 바뀌지 않은 작품이면 보이는 상태로 보고 exposed 는 true, 나머지 값은 비운 채 돌려줍니다. " +
            "필요한 권한은 issue:read 입니다. 담당 채널 제한은 없습니다. 조회만 하므로 상태를 바꾸지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "작품의 노출 상태를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED contentId 가 숫자가 아니거나 1 보다 작으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:read 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/exposures/{contentId}")
    @PreAuthorize("@ss.hasPermission('issue:read')")
    fun exposure(
        @Parameter(description = "작품 번호입니다. 1 이상이어야 합니다.", example = "1", required = true)
        @PathVariable contentId: Long,
    ): ExposureView =
        exposureService.exposure(SecurityFrameworkUtils.loginUser(), contentId)

    @Operation(
        summary = "작품 숨기기",
        description = "작품을 숨김 상태로 바꿉니다. 숨긴 작품은 새로 편성하거나 게시할 수 없습니다. " +
            "필요한 권한은 exposure:write 입니다. 승인을 거친 실행으로만 할 수 있어서, X-Approval-Id 머리글에 1 이상의 승인 번호를 넣고 서비스 토큰으로 불러야 합니다. " +
            "사용자가 직접 부르면 APPROVAL_REQUIRED 로 거절합니다. 담당 채널 제한은 없습니다. " +
            "본문에는 숨기게 된 원인 이슈 번호 issueId 와 바꾸는 이유 reason 이 꼭 있어야 하고, 그 이슈가 실제로 있어야 합니다. reason 은 500자를 넘을 수 없습니다. " +
            "보이는 상태에서만 숨길 수 있습니다. 같은 승인 번호로 이미 숨긴 작품이면 아무것도 바꾸지 않고 지금 상태를 그대로 돌려주고, 다른 승인 번호로 이미 숨긴 작품이면 INVALID_STATE 로 거절합니다. " +
            "노출 상태 행을 잠그고 version 값이 처음 읽은 값과 같을 때만 고치며, 그사이 다른 요청이 먼저 바꿨으면 CONFLICT 로 거절합니다. 고칠 때마다 version 은 1씩 오릅니다. " +
            "성공하면 바뀌기 전과 후를 담아 exposure.hide 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 작품 번호, 본문, 승인 번호를 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 셋 중 하나라도 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "숨긴 뒤의 노출 상태를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 본문을 읽을 수 없거나, contentId 가 1 보다 작거나, issueId 가 없거나 1 보다 작거나, reason 이 비었거나 500자를 넘거나, 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED exposure:write 권한이 없으면 납니다. APPROVAL_REQUIRED X-Approval-Id 가 없거나 1 보다 작거나, 서비스 토큰이 아닌 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND issueId 에 맞는 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 이미 숨긴 작품이면 납니다. CONFLICT 다른 요청이 먼저 노출 상태를 바꿔 version 이 맞지 않거나, 같은 작품의 첫 숨김이 동시에 들어오거나, 같은 멱등 키 요청이 동시에 들어오면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "422",
                description = "IDEMPOTENCY_MISMATCH 같은 멱등 키로 다른 내용이나 다른 작업의 요청을 보내면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 같은 멱등 키로 저장된 처음 결과가 비어 있거나 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/exposures/{contentId}/hide")
    @PreAuthorize("@ss.hasPermission('exposure:write')")
    fun hide(
        @Parameter(description = "숨길 작품 번호입니다. 1 이상이어야 합니다.", example = "1", required = true)
        @PathVariable contentId: Long,
        @RequestBody command: ExposureHideCommand,
        @Parameter(
            name = Headers.APPROVAL_ID,
            description = "승인된 요청 번호입니다. 1 이상이어야 하고 서비스 토큰으로 부를 때만 인정합니다. 빠지면 APPROVAL_REQUIRED 로 거절합니다.",
            example = "42",
        )
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): ExposureView = exposureService.hide(SecurityFrameworkUtils.loginUser(), contentId, command, approvalId, idempotencyKey)

    @Operation(
        summary = "작품 숨김 해제",
        description = "숨긴 작품을 다시 보이는 상태로 바꿉니다. 원인 이슈 번호는 그대로 두고 이유, 승인 번호, 바꾼 사람, 바꾼 시각을 새로 남깁니다. " +
            "필요한 권한은 exposure:write 입니다. 승인을 거친 실행으로만 할 수 있어서, X-Approval-Id 머리글에 1 이상의 승인 번호를 넣고 서비스 토큰으로 불러야 합니다. " +
            "사용자가 직접 부르면 APPROVAL_REQUIRED 로 거절합니다. 담당 채널 제한은 없습니다. " +
            "본문의 reason 은 꼭 있어야 하고 500자를 넘을 수 없습니다. 원인 이슈 번호는 받지 않습니다. " +
            "숨긴 상태에서만 풀 수 있습니다. 노출 상태가 한 번도 바뀌지 않았거나 이미 보이는 작품이면 INVALID_STATE 로 거절하고, 같은 승인 번호로 이미 숨김을 푼 작품이면 아무것도 바꾸지 않고 지금 상태를 그대로 돌려줍니다. " +
            "노출 상태 행을 잠그고 version 값이 처음 읽은 값과 같을 때만 고치며, 그사이 다른 요청이 먼저 바꿨으면 CONFLICT 로 거절합니다. 고칠 때마다 version 은 1씩 오릅니다. " +
            "성공하면 바뀌기 전과 후를 담아 exposure.restore 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 작품 번호, 본문, 승인 번호를 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 셋 중 하나라도 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "숨김을 푼 뒤의 노출 상태를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 본문을 읽을 수 없거나, contentId 가 1 보다 작거나, reason 이 비었거나 500자를 넘거나, 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED exposure:write 권한이 없으면 납니다. APPROVAL_REQUIRED X-Approval-Id 가 없거나 1 보다 작거나, 서비스 토큰이 아닌 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 숨김 처리되지 않은 작품이면 납니다. CONFLICT 다른 요청이 먼저 노출 상태를 바꿔 version 이 맞지 않거나, 같은 멱등 키 요청이 동시에 들어오면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "422",
                description = "IDEMPOTENCY_MISMATCH 같은 멱등 키로 다른 내용이나 다른 작업의 요청을 보내면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 같은 멱등 키로 저장된 처음 결과가 비어 있거나 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/exposures/{contentId}/restore")
    @PreAuthorize("@ss.hasPermission('exposure:write')")
    fun restore(
        @Parameter(description = "숨김을 풀 작품 번호입니다. 1 이상이어야 합니다.", example = "1", required = true)
        @PathVariable contentId: Long,
        @RequestBody command: ExposureRestoreCommand,
        @Parameter(
            name = Headers.APPROVAL_ID,
            description = "승인된 요청 번호입니다. 1 이상이어야 하고 서비스 토큰으로 부를 때만 인정합니다. 빠지면 APPROVAL_REQUIRED 로 거절합니다.",
            example = "43",
        )
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): ExposureView = exposureService.restore(SecurityFrameworkUtils.loginUser(), contentId, command, approvalId, idempotencyKey)

    @Operation(
        summary = "운영 요약 조회",
        description = "운영 첫 화면에 보여 줄 숫자 네 가지를 돌려줍니다. " +
            "필요한 권한은 schedule:read 나 issue:read 중 하나 이상입니다. 가진 권한에 따라 볼 수 있는 숫자가 다릅니다. " +
            "schedule:read 가 있으면 내 담당 채널에서 오늘 서울 날짜에 시작하는 취소되지 않은 편성 수와 초안 편성 수를 셉니다. 담당 채널이 없거나 권한이 없으면 0 입니다. " +
            "issue:read 가 있으면 해결되지 않은 이슈 수를 심각도별로 세고 숨긴 작품 수를 셉니다. 권한이 없으면 모두 0 입니다. " +
            "심각도별 수에는 LOW, MEDIUM, HIGH, CRITICAL 네 값이 늘 모두 들어갑니다. 조회만 하므로 상태를 바꾸지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "운영 요약을 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:read 와 issue:read 권한이 모두 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/summary")
    @PreAuthorize("@ss.hasAnyPermissions('schedule:read', 'issue:read')")
    fun summary(): SummaryView = summaryService.summary(SecurityFrameworkUtils.loginUser())
}
