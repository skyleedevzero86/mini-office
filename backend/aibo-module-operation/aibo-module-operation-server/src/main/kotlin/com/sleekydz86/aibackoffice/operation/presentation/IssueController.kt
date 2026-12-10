package com.sleekydz86.aibackoffice.operation.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.framework.web.core.list.toPageable
import com.sleekydz86.aibackoffice.operation.application.CommentView
import com.sleekydz86.aibackoffice.operation.application.IssueAssignCommand
import com.sleekydz86.aibackoffice.operation.application.IssueCommentCommand
import com.sleekydz86.aibackoffice.operation.application.IssueCreateCommand
import com.sleekydz86.aibackoffice.operation.application.IssueDetailView
import com.sleekydz86.aibackoffice.operation.application.IssueFilter
import com.sleekydz86.aibackoffice.operation.application.IssueResolveCommand
import com.sleekydz86.aibackoffice.operation.application.IssueService
import com.sleekydz86.aibackoffice.operation.application.IssueView
import com.sleekydz86.aibackoffice.operation.domain.IssueStatus
import com.sleekydz86.aibackoffice.operation.domain.IssueType
import com.sleekydz86.aibackoffice.operation.domain.Severity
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
import org.springframework.data.domain.Sort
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
    name = "운영 이슈",
    description = "재생 오류, 메타데이터 오류, 방영 권리, 상태 어긋남 같은 운영 이슈를 등록하고 찾아봅니다. " +
        "이슈는 OPEN 접수에서 담당자를 배정하면 ASSIGNED, 해결 내용을 적으면 RESOLVED 로 바뀝니다. " +
        "댓글은 사람이 쓴 것과 에이전트가 쓴 것을 HUMAN 과 AGENT 로 나눠 남깁니다. " +
        "이슈에 담당 채널 channelCode 가 적혀 있으면 그 채널을 맡은 사람만 목록에서 보고, 열고, 배정하고, 댓글을 달고, 해결하고, 첨부를 다룰 수 있습니다. " +
        "채널이 비어 있는 이슈는 모든 채널 공통 이슈라서 권한만 있으면 누구나 봅니다.",
)
@RestController
@RequestMapping("/api/operation/issues")
class IssueController(private val issueService: IssueService) {

    @Operation(
        summary = "이슈 목록 조회",
        description = "운영 이슈를 조건에 맞춰 나눠서 돌려줍니다. 이슈 목록 화면에서 씁니다. " +
            "필요한 권한은 issue:read 입니다. 내가 맡은 채널의 이슈와 채널이 없는 공통 이슈만 나옵니다. " +
            "q 를 주면 제목이나 본문에 그 글자가 들어간 이슈를 대소문자 구분 없이 찾습니다. " +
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
                description = "정렬 기준입니다. createdAt, severity, status, id 중 하나입니다. 주지 않거나 다른 값이면 createdAt 내림차순으로 정렬합니다.",
                example = "createdAt",
                schema = Schema(type = "string", allowableValues = ["createdAt", "severity", "status", "id"]),
            ),
            Parameter(
                name = "_order",
                `in` = ParameterIn.QUERY,
                description = "정렬 방향입니다. asc 면 오름차순이고, 그 밖의 값이거나 비우면 내림차순입니다. _sort 가 올바를 때만 씁니다.",
                example = "desc",
                schema = Schema(type = "string", allowableValues = ["asc", "desc"]),
            ),
        ],
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "이슈 목록을 돌려줍니다.",
                headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 이슈 건수입니다.", schema = Schema(type = "integer"))],
            ),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED type, severity, status 가 정해진 값이 아니거나 contentId 가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:read 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping
    @PreAuthorize("@ss.hasPermission('issue:read')")
    fun issues(
        @Parameter(
            description = "이슈 유형입니다. PLAYBACK_ERROR 는 재생 오류, META_ERROR 는 메타데이터 오류, RIGHTS 는 방영 권리 문제, " +
                "CONSISTENCY 는 서비스끼리 상태가 어긋난 문제입니다. 비우면 모든 유형을 봅니다.",
            example = "PLAYBACK_ERROR",
        )
        @RequestParam(required = false) type: IssueType?,
        @Parameter(description = "심각도입니다. LOW 는 낮음, MEDIUM 은 보통, HIGH 는 높음, CRITICAL 은 매우 심각입니다. 비우면 모든 심각도를 봅니다.", example = "CRITICAL")
        @RequestParam(required = false) severity: Severity?,
        @Parameter(description = "이슈 상태입니다. OPEN 은 접수, ASSIGNED 는 담당자 배정, RESOLVED 는 해결입니다. 비우면 모든 상태를 봅니다.", example = "OPEN")
        @RequestParam(required = false) status: IssueStatus?,
        @Parameter(description = "이슈가 걸린 작품 번호입니다. 비우면 모든 작품을 봅니다.", example = "1")
        @RequestParam(required = false) contentId: Long?,
        @Parameter(description = "제목이나 본문에서 찾을 글자입니다. 앞뒤 공백을 지우고 앞 100자까지만 씁니다. 비우면 글자로 거르지 않습니다.", example = "재생")
        @RequestParam(required = false) q: String?,
        @Parameter(
            description = "담당 채널 코드로 거릅니다. 대소문자를 가리지 않습니다. 내가 맡은 채널만 고를 수 있습니다. " +
                "비우면 내가 맡은 채널의 이슈와 채널이 없는 공통 이슈를 모두 봅니다.",
            example = "TVN",
        )
        @RequestParam(required = false) channelCode: String?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<IssueView>> {
        val page = issueService.issues(
            SecurityFrameworkUtils.loginUser(),
            IssueFilter(type, severity, status, contentId, q, channelCode),
            query.toPageable(SORTABLE, DEFAULT_SORT),
        )
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "이슈 상세 조회",
        description = "이슈 한 건과 그 이슈의 댓글 전체를 돌려줍니다. 댓글은 먼저 쓴 순서로 줍니다. 이슈 상세 화면에서 씁니다. " +
            "필요한 권한은 issue:read 입니다. 이슈에 담당 채널이 적혀 있으면 그 채널을 맡은 사람만 할 수 있고, 채널이 없는 공통 이슈는 권한만 있으면 됩니다. 조회만 하므로 상태를 바꾸지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "이슈와 댓글 목록을 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED issueId 가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:read 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/{issueId}")
    @PreAuthorize("@ss.hasPermission('issue:read')")
    fun issue(
        @Parameter(description = "이슈 번호입니다.", example = "1", required = true)
        @PathVariable issueId: Long,
    ): IssueDetailView = issueService.issue(SecurityFrameworkUtils.loginUser(), issueId)

    @Operation(
        summary = "이슈 등록",
        description = "새 운영 이슈를 OPEN 상태로 등록합니다. 등록한 사람은 로그인한 실제 사용자 번호로 남습니다. " +
            "필요한 권한은 issue:write 입니다. 승인은 필요 없습니다. channelCode 를 적으면 내가 맡은 채널이어야 하고, 비우면 모든 채널이 보는 공통 이슈가 됩니다. " +
            "type 은 PLAYBACK_ERROR, META_ERROR, RIGHTS, CONSISTENCY 중 하나이고, severity 는 LOW, MEDIUM, HIGH, CRITICAL 중 하나입니다. 둘 다 대소문자를 가리지 않습니다. " +
            "title 은 200자, description 은 10000자를 넘을 수 없고 앞뒤 공백을 지운 뒤 비어 있으면 안 됩니다. contentId 를 주면 1 이상이어야 합니다. " +
            "성공하면 issue.create 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 요청 본문을 다시 보내면 다시 등록하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 다른 본문을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다. 성공한 요청만 기록하므로 실패한 요청은 같은 키로 다시 보낼 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "등록한 이슈를 돌려줍니다. 같은 멱등 키로 다시 보낸 요청이면 처음 결과를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 본문을 읽을 수 없거나, type 이나 severity 가 없거나 정해진 값이 아니거나, title 이나 description 이 비었거나 너무 길거나, " +
                    "contentId 가 1 보다 작거나, 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:write 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "CONFLICT 같은 멱등 키 요청이 동시에 들어와 기록이 겹치면 납니다.",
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
    @PostMapping
    @PreAuthorize("@ss.hasPermission('issue:write')")
    fun create(
        @RequestBody command: IssueCreateCommand,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): IssueView = issueService.create(SecurityFrameworkUtils.loginUser(), command, idempotencyKey)

    @Operation(
        summary = "이슈 담당자 배정",
        description = "이슈에 담당자를 배정하고 상태를 ASSIGNED 로 바꿉니다. 이미 담당자가 있으면 새 담당자로 바꿉니다. " +
            "필요한 권한은 issue:write 입니다. 승인은 필요 없습니다. 이슈에 담당 채널이 적혀 있으면 그 채널을 맡은 사람만 할 수 있고, 채널이 없는 공통 이슈는 권한만 있으면 됩니다. " +
            "OPEN 이나 ASSIGNED 상태에서만 배정할 수 있고, RESOLVED 상태면 INVALID_STATE 로 거절합니다. " +
            "assigneeId 는 1 이상이어야 합니다. 배정하기 전에 auth 에 그 번호의 계정이 있는지, 사용 중인 계정인지, issue:read 권한이 있는지 확인하고 하나라도 아니면 배정하지 않습니다. " +
            "같은 이슈를 동시에 바꾸지 않게 이슈를 잠그고 처리합니다. 성공하면 바뀌기 전과 후를 담아 issue.assign 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 이슈 번호와 본문을 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 이슈 번호나 본문이 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "담당자가 배정된 이슈를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 본문을 읽을 수 없거나, assigneeId 가 없거나 1 보다 작거나, issueId 가 숫자가 아니거나, 멱등 키가 64자를 넘으면 납니다. 담당자 계정이 auth 에 없거나, 승인 대기나 정지나 탈퇴 상태거나, issue:read 권한이 없어도 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:write 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 이미 해결된 이슈면 납니다. CONFLICT 같은 멱등 키 요청이 동시에 들어와 기록이 겹치면 납니다.",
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
            ApiResponse(
                responseCode = "502",
                description = "UPSTREAM_FAILED auth 에 담당자를 확인하지 못하면 납니다. 이때는 배정하지 않습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "503",
                description = "SERVICE_NOT_CONFIGURED 담당자를 확인할 auth 주소가 설정되지 않았으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/{issueId}/assign")
    @PreAuthorize("@ss.hasPermission('issue:write')")
    fun assign(
        @Parameter(description = "담당자를 배정할 이슈 번호입니다.", example = "1", required = true)
        @PathVariable issueId: Long,
        @RequestBody command: IssueAssignCommand,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): IssueView = issueService.assign(SecurityFrameworkUtils.loginUser(), issueId, command, idempotencyKey)

    @Operation(
        summary = "이슈 댓글 달기",
        description = "이슈에 댓글을 답니다. 이슈 상태와 관계없이 해결된 이슈에도 달 수 있고, 이슈 상태는 바꾸지 않습니다. " +
            "필요한 권한은 issue:write 입니다. 승인은 필요 없습니다. 이슈에 담당 채널이 적혀 있으면 그 채널을 맡은 사람만 할 수 있고, 채널이 없는 공통 이슈는 권한만 있으면 됩니다. " +
            "작성자는 로그인한 실제 사용자 번호로 남습니다. 작성 구분은 요청한 쪽의 행위자 종류로 정합니다. " +
            "사용자 토큰에 X-Actor-Type 머리글을 AGENT 로 붙여 보내면 에이전트가 쓴 댓글로 보고 AGENT 로 남기고, 그 밖에는 모두 HUMAN 으로 남깁니다. " +
            "서비스 토큰으로 부르면 X-Actor-Type 머리글을 보지 않으므로 HUMAN 으로 남습니다. " +
            "body 는 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 10000자를 넘을 수 없습니다. 성공하면 issue.comment 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 이슈 번호와 본문을 다시 보내면 댓글을 또 달지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 이슈 번호나 본문이 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @Parameters(
        value = [
            Parameter(
                name = Headers.ACTOR_TYPE,
                `in` = ParameterIn.HEADER,
                description = "요청한 쪽의 행위자 종류입니다. AGENT 로 보내면 사용자 토큰일 때 댓글을 에이전트 댓글로 남깁니다. 비우거나 다른 값이면 사람 댓글로 남깁니다.",
                example = "AGENT",
                schema = Schema(type = "string", allowableValues = ["HUMAN", "AGENT", "SYSTEM"]),
            ),
        ],
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "단 댓글을 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 본문을 읽을 수 없거나, body 가 비었거나 10000자를 넘거나, issueId 가 숫자가 아니거나, 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:write 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "CONFLICT 같은 멱등 키 요청이 동시에 들어와 기록이 겹치면 납니다.",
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
    @PostMapping("/{issueId}/comments")
    @PreAuthorize("@ss.hasPermission('issue:write')")
    fun comment(
        @Parameter(description = "댓글을 달 이슈 번호입니다.", example = "1", required = true)
        @PathVariable issueId: Long,
        @RequestBody command: IssueCommentCommand,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): CommentView = issueService.comment(SecurityFrameworkUtils.loginUser(), issueId, command, idempotencyKey)

    @Operation(
        summary = "이슈 해결",
        description = "이슈에 해결 내용을 적고 상태를 RESOLVED 로 바꿉니다. 해결한 시각도 함께 남습니다. " +
            "필요한 권한은 issue:write 입니다. 승인은 필요 없습니다. 이슈에 담당 채널이 적혀 있으면 그 채널을 맡은 사람만 할 수 있고, 채널이 없는 공통 이슈는 권한만 있으면 됩니다. " +
            "ASSIGNED 상태에서만 해결할 수 있습니다. OPEN 상태면 담당자를 먼저 배정해야 한다며 INVALID_STATE 로 거절하고, 이미 RESOLVED 면 INVALID_STATE 로 거절합니다. " +
            "resolution 은 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 10000자를 넘을 수 없습니다. " +
            "같은 이슈를 동시에 바꾸지 않게 이슈를 잠그고 처리합니다. 성공하면 바뀌기 전과 후를 담아 issue.resolve 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 이슈 번호와 본문을 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 이슈 번호나 본문이 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "해결된 이슈를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 본문을 읽을 수 없거나, resolution 이 비었거나 10000자를 넘거나, issueId 가 숫자가 아니거나, 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:write 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 담당자가 아직 배정되지 않은 OPEN 이슈이거나 이미 해결된 이슈면 납니다. CONFLICT 같은 멱등 키 요청이 동시에 들어와 기록이 겹치면 납니다.",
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
    @PostMapping("/{issueId}/resolve")
    @PreAuthorize("@ss.hasPermission('issue:write')")
    fun resolve(
        @Parameter(description = "해결할 이슈 번호입니다.", example = "3", required = true)
        @PathVariable issueId: Long,
        @RequestBody command: IssueResolveCommand,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): IssueView = issueService.resolve(SecurityFrameworkUtils.loginUser(), issueId, command, idempotencyKey)

    companion object {
        private val SORTABLE = setOf("createdAt", "severity", "status", "id")
        private val DEFAULT_SORT: Sort = Sort.by(Sort.Direction.DESC, "createdAt")
    }
}
