package com.sleekydz86.aibackoffice.governance.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.governance.api.ToolPolicyResponse
import com.sleekydz86.aibackoffice.governance.application.ApprovalDecisionCommand
import com.sleekydz86.aibackoffice.governance.application.ApprovalFilter
import com.sleekydz86.aibackoffice.governance.application.ApprovalStats
import com.sleekydz86.aibackoffice.governance.application.ApprovalService
import com.sleekydz86.aibackoffice.governance.application.ApprovalSubmitCommand
import com.sleekydz86.aibackoffice.governance.application.ToolPolicyService
import com.sleekydz86.aibackoffice.governance.application.ToolPolicyUpdateCommand
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatus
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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "툴 정책과 승인",
    description = "에이전트와 사람이 쓰는 툴의 위험도, 필요 권한, 승인 대기 시간을 보고 바꿉니다. " +
        "위험도가 WRITE_HIGH 인 툴은 승인 요청을 먼저 올리고, 다른 승인자가 승인해야 mcp-server 가 실행합니다. " +
        "승인, 반려, 만료, 실행 결과는 모두 감사 기록과 알림으로 남습니다.",
)
@RestController
@RequestMapping("/api/governance")
class GovernanceController(
    private val toolPolicyService: ToolPolicyService,
    private val approvalService: ApprovalService,
) {

    @Operation(
        summary = "툴 정책 목록 조회",
        description = "등록된 모든 툴의 실행 정책을 업무 묶음과 툴 이름 순서로 돌려줍니다. 어떤 툴이 승인을 거쳐야 하는지, 어떤 권한이 필요한지 볼 때 씁니다. " +
            "로그인만 하면 부를 수 있고 따로 필요한 권한은 없습니다. 조회만 하므로 상태가 바뀌지 않고 감사 기록도 남지 않습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "툴 정책 목록을 돌려줍니다."),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/tool-policies")
    fun policies(): List<ToolPolicyResponse> = toolPolicyService.policies()

    @Operation(
        summary = "툴 정책 변경",
        description = "툴 하나의 위험도, 필요 권한, 사용 여부, 승인 대기 시간을 바꿉니다. 요청 본문에 보낸 항목만 바꾸고 빠진 항목은 지금 값을 둡니다. " +
            "policy:write 권한이 필요하고, 승인 절차 없이 바로 반영됩니다. " +
            "필요 권한은 실제 권한 코드 11개와 approval:read:self 만 받습니다. approval:read:self 는 실제 권한이 아니라 누구나 쓸 수 있다는 뜻입니다. " +
            "승인 대기 시간은 0분부터 10080분까지이며, 0 이면 승인 요청을 만들 때 서버 기본값 1440분을 씁니다. 바꾼 대기 시간은 이미 올라온 요청에는 적용되지 않습니다. " +
            "위험도를 WRITE_HIGH 가 아닌 값으로 바꾸면 그 툴로는 새 승인 요청을 만들 수 없습니다. 사용을 끄면 새 요청과 승인 뒤 실행이 모두 TOOL_DISABLED 로 막힙니다. " +
            "바꾸기 전과 뒤 값을 담아 tool_policy.update 감사 기록을 남깁니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "바뀐 뒤의 툴 정책을 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 위험도가 READ, WRITE_LOW, WRITE_HIGH 가 아니거나, 없는 권한 코드이거나, 승인 대기 시간이 0부터 10080 밖이거나, 본문을 읽을 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED policy:write 권한이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 이 이름의 툴 정책이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PutMapping("/tool-policies/{toolName}")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun updatePolicy(
        @Parameter(description = "바꿀 툴 이름입니다. 대소문자까지 정확히 맞아야 합니다.", example = "schedule_publish_slot", required = true)
        @PathVariable toolName: String,
        @RequestBody command: ToolPolicyUpdateCommand,
    ): ToolPolicyResponse =
        toolPolicyService.update(SecurityFrameworkUtils.loginUser(), toolName, command)

    @Operation(
        summary = "승인 요청 목록 조회",
        description = "승인 요청을 올라온 시각 순서로 돌려줍니다. 기본은 최근 요청부터입니다. 로그인만 하면 부를 수 있습니다. " +
            "approval:decide 권한이 있으면 모든 사람의 요청을 보고, 없으면 mine 값과 상관없이 내가 올린 요청만 봅니다. approval:decide 가 있어도 mine 을 true 로 주면 내 요청만 봅니다. " +
            "에이전트가 나를 대신해 올린 요청도 내 요청으로 칩니다. 전체 건수는 응답 머리글 x-total-count 에 담깁니다. 조회만 하므로 상태가 바뀌지 않습니다.",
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
            description = "정렬 방향입니다. asc 면 오래된 요청부터, 그 밖의 값이나 빈 값이면 최근 요청부터 줍니다. 정렬 기준은 항상 올라온 시각입니다.",
            example = "desc",
            schema = Schema(type = "string", allowableValues = ["asc", "desc"], defaultValue = "desc"),
        ),
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "승인 요청 목록을 돌려줍니다.",
            headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 건수입니다.", schema = Schema(type = "integer"))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED status 나 mine 값 형식이 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/approvals")
    fun approvals(
        @Parameter(
            description = "이 상태의 요청만 봅니다. 비우면 모든 상태를 봅니다. PENDING 은 결정 대기, APPROVED 는 승인되어 실행하는 중, REJECTED 는 반려, EXPIRED 는 만료, EXECUTED 는 실행 성공, FAILED 는 실행 실패입니다.",
            example = "PENDING",
        )
        @RequestParam(required = false) status: ApprovalStatus?,
        @Parameter(description = "true 면 내가 올린 요청만 봅니다. 기본값은 false 입니다. approval:decide 권한이 없으면 이 값과 상관없이 내 요청만 봅니다.", example = "false")
        @RequestParam(required = false, defaultValue = "false") mine: Boolean,
        @Parameter(description = "이 글자가 툴 이름, 요청한 사람 이름, 사유에 들어간 요청만 봅니다. 앞뒤 공백을 빼고 100자까지 쓰며 비우면 모두 봅니다.", example = "편성")
        @RequestParam(required = false) q: String?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<ApprovalResponse>> {
        val page = approvalService.list(SecurityFrameworkUtils.loginUser(), ApprovalFilter(status, mine, q), query)
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "승인 요청 집계",
        description = "상태별 승인 요청 수와 날짜별 요청, 승인, 반려 수를 돌려줍니다. 대시보드 차트에 씁니다. " +
            "approval:decide 권한이 있으면 모든 요청을 세고, 없으면 내가 올린 요청만 셉니다. 날짜는 서울 시간 기준이며 요청이 없는 날도 0으로 채웁니다. " +
            "승인 수에는 승인 뒤 실행에 성공하거나 실패한 요청도 결정한 날에 들어갑니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "상태별 수와 날짜별 수를 돌려줍니다."),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/approvals/stats")
    fun approvalStats(
        @Parameter(description = "오늘까지 며칠을 셀지 정합니다. 7일부터 90일까지이며 밖의 값은 가까운 끝값으로 바꿉니다. 기본값은 14일입니다.", example = "14")
        @RequestParam(required = false, defaultValue = "14") days: Int,
    ): ApprovalStats = approvalService.stats(SecurityFrameworkUtils.loginUser(), days)

    @Operation(
        summary = "승인 요청 상세 조회",
        description = "승인 요청 한 건의 인자, 상태, 결정 의견, 실행 결과를 돌려줍니다. 로그인만 하면 부를 수 있습니다. " +
            "approval:decide 권한이 있으면 모든 요청을 보고, 없으면 내가 올린 요청만 봅니다. 남의 요청이면 있는지 없는지 드러내지 않으려고 NOT_FOUND 로 답합니다. 조회만 하므로 상태가 바뀌지 않습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "승인 요청 한 건을 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 승인 요청 번호가 숫자가 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 요청이 없거나, approval:decide 권한 없이 남의 요청을 보려 하면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/approvals/{approvalId}")
    fun approval(
        @Parameter(description = "승인 요청 번호입니다.", example = "42", required = true)
        @PathVariable approvalId: Long,
    ): ApprovalResponse =
        approvalService.get(SecurityFrameworkUtils.loginUser(), approvalId)

    @Operation(
        summary = "승인 요청 만들기",
        description = "사람이 화면에서 위험한 툴을 바로 실행하지 않고 승인 요청으로 올립니다. 로그인만 하면 부를 수 있지만, 툴 정책의 필요 권한을 가지고 있어야 합니다. 필요 권한이 approval:read:self 인 툴은 누구나 올릴 수 있습니다. " +
            "툴 정책이 있어야 하고, 사용 중이어야 하며, 위험도가 WRITE_HIGH 여야 합니다. 인자에 channelCode 가 있으면 대문자로 바꾸어 요청 대상 채널로 저장하고, 요청한 사람이 그 채널을 맡고 있어야 합니다. " +
            "schedule_ 로 시작하는 편성 툴에 slotId 가 있으면 요청한 사람의 토큰으로 operation 에서 그 편성을 읽어 실제 채널을 요청 대상 채널로 저장합니다. channelCode 를 함께 적었는데 편성의 채널과 다르면 거절합니다. " +
            "새 요청은 PENDING 상태로 저장됩니다. 툴 정책의 승인 대기 시간이 지나면 만료 처리기가 기본 1분마다 돌며 EXPIRED 로 바꿉니다. 대기 시간이 0 이면 1440분을 씁니다. " +
            "approval.request 감사 기록이 PENDING 결과로 남고, approval:decide 권한을 가진 사람 가운데 대상 채널을 맡은 사람에게 APPROVAL_REQUEST 알림이 갑니다. 대상 채널이 없으면 approval:decide 권한을 가진 사람 모두가 받고, 요청한 본인은 받지 않습니다. " +
            "Idempotency-Key 머리글을 주면 같은 사람이 같은 키로 다시 보냈을 때 새로 만들지 않고 처음 만든 요청을 그대로 돌려줍니다. 이때 본문이 달라도 비교하지 않습니다. 머리글이 없으면 보낼 때마다 새 요청을 만듭니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "만든 승인 요청이나, 같은 멱등 키로 이미 만든 승인 요청을 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED toolName 이 비었거나, 승인을 거치지 않아도 되는 툴이거나, 에이전트 대화로만 요청할 수 있는 revert_change 이거나, 적은 channelCode 가 편성의 실제 채널과 다르거나, 이유가 2000자를 넘거나, 본문을 읽을 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 툴 정책의 필요 권한이 없으면 납니다. TOOL_DISABLED 사용이 꺼진 툴이면 납니다. SCOPE_DENIED 인자의 channelCode 채널이나 편성의 실제 채널을 맡고 있지 않거나 편성을 볼 권한이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 없는 툴 이름이거나 slotId 편성을 찾을 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "502",
            description = "UPSTREAM_FAILED 편성 채널을 operation 에 확인하지 못하면 납니다. 승인 요청은 만들어지지 않습니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "503",
            description = "SERVICE_NOT_CONFIGURED operation 주소 설정이 비어 있어 편성 채널을 확인할 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/approvals")
    fun submit(
        @RequestBody command: ApprovalSubmitCommand,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            `in` = ParameterIn.HEADER,
            description = "같은 요청을 두 번 만들지 않게 하는 멱등 키입니다. 앞뒤 공백을 빼고 요청한 사람 번호와 이어 붙여 100자까지 씁니다. 같은 사람이 같은 키로 다시 보내면 처음 요청을 돌려줍니다. 빼면 매번 새 요청을 만듭니다.",
            example = "publish-slot-42-20261202",
            required = false,
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): ApprovalResponse = approvalService.submitByHuman(SecurityFrameworkUtils.loginUser(), command, idempotencyKey)

    @Operation(
        summary = "승인 요청 승인",
        description = "결정을 기다리는 승인 요청을 승인하고, 곧바로 mcp-server 에 툴 실행을 맡깁니다. approval:decide 권한이 필요합니다. 요청 본문은 빼도 됩니다. " +
            "자기가 올린 요청은 승인할 수 없습니다. 에이전트가 나를 대신해 올린 요청도 내 요청입니다. 요청에 대상 채널이 있으면 승인자가 그 채널을 맡고 있어야 합니다. " +
            "PENDING 상태이고 만료 시각 전인 요청만 승인할 수 있습니다. 상태는 PENDING 일 때만 APPROVED 로 바꾸는 조건부 변경이라서, 두 사람이 동시에 눌러도 한 번만 승인되고 늦은 쪽은 INVALID_STATE 를 받습니다. " +
            "승인이 저장되면 approval.approve 감사 기록을 남깁니다. 그다음 auth 에서 요청한 사람 대신 일하는 서비스 토큰을 받고, 요청한 사람이 지금도 필요 권한과 대상 채널을 가지고 있는지 다시 확인한 뒤 " +
            "mcp-server 의 승인 실행 주소를 approval:승인번호 형식의 멱등 키로 부릅니다. 실행에 성공하면 상태가 EXECUTED, 실패하면 FAILED 가 되고 실패 이유는 result 의 code 와 message 에 남습니다. " +
            "실행 실패는 오류 응답이 아니라 200 응답의 status 로 알려 줍니다. auth 나 mcp-server 주소 설정이 비었을 때, 툴이 그 사이 꺼졌을 때, 요청한 사람의 권한이나 채널이 빠졌을 때, 연동 호출이 실패했을 때도 FAILED 가 됩니다. " +
            "approval.execute 감사 기록이 남고, 요청한 사람에게 APPROVAL_APPROVED 알림과 APPROVAL_EXECUTED 또는 APPROVAL_FAILED 알림이 갑니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "실행까지 마친 승인 요청을 돌려줍니다. status 가 EXECUTED 면 실행 성공, FAILED 면 실행 실패입니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 의견이 2000자를 넘거나, 승인 요청 번호가 숫자가 아니거나, 본문을 읽을 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED approval:decide 권한이 없으면 납니다. SELF_APPROVAL 자기 요청을 승인하려 하면 납니다. SCOPE_DENIED 요청 대상 채널을 맡고 있지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 승인 요청이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "409",
            description = "INVALID_STATE 이미 결정되었거나 만료된 요청이거나, 만료 시각이 지났거나, 다른 승인자가 먼저 결정했거나, 실행 결과를 남기려는 순간 상태가 이미 바뀌었으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/approvals/{approvalId}/approve")
    @PreAuthorize("@ss.hasPermission('approval:decide')")
    fun approve(
        @Parameter(description = "승인할 승인 요청 번호입니다.", example = "42", required = true)
        @PathVariable approvalId: Long,
        @RequestBody(required = false) command: ApprovalDecisionCommand?,
    ): ApprovalResponse =
        approvalService.approve(SecurityFrameworkUtils.loginUser(), approvalId, command ?: ApprovalDecisionCommand())

    @Operation(
        summary = "승인 요청 반려",
        description = "결정을 기다리는 승인 요청을 반려합니다. 반려된 요청의 툴은 실행되지 않습니다. approval:decide 권한이 필요하고, 반려 의견 comment 는 꼭 적어야 합니다. " +
            "자기가 올린 요청은 반려할 수 없고, 요청에 대상 채널이 있으면 그 채널을 맡고 있어야 합니다. PENDING 상태이고 만료 시각 전인 요청만 반려할 수 있습니다. " +
            "상태는 PENDING 일 때만 REJECTED 로 바꾸는 조건부 변경이라서 한 번만 결정됩니다. " +
            "반려 이유를 담아 approval.reject 감사 기록을 남기고, 요청한 사람에게 반려 이유가 담긴 APPROVAL_REJECTED 알림이 갑니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "REJECTED 상태가 된 승인 요청을 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 반려 의견이 비었거나, 2000자를 넘거나, 승인 요청 번호가 숫자가 아니거나, 본문이 없거나 읽을 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED approval:decide 권한이 없으면 납니다. SELF_APPROVAL 자기 요청을 반려하려 하면 납니다. SCOPE_DENIED 요청 대상 채널을 맡고 있지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 승인 요청이 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "409",
            description = "INVALID_STATE 이미 결정되었거나 만료된 요청이거나, 만료 시각이 지났거나, 다른 승인자가 먼저 결정했으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/approvals/{approvalId}/reject")
    @PreAuthorize("@ss.hasPermission('approval:decide')")
    fun reject(
        @Parameter(description = "반려할 승인 요청 번호입니다.", example = "42", required = true)
        @PathVariable approvalId: Long,
        @RequestBody command: ApprovalDecisionCommand,
    ): ApprovalResponse =
        approvalService.reject(SecurityFrameworkUtils.loginUser(), approvalId, command)
}
