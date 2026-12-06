package com.sleekydz86.aibackoffice.operation.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.framework.web.core.list.toPageable
import com.sleekydz86.aibackoffice.operation.application.ChannelView
import com.sleekydz86.aibackoffice.operation.application.ConflictQuery
import com.sleekydz86.aibackoffice.operation.application.ConflictView
import com.sleekydz86.aibackoffice.operation.application.ScheduleService
import com.sleekydz86.aibackoffice.operation.application.ScheduleSlotView
import com.sleekydz86.aibackoffice.operation.application.SlotDraftCommand
import com.sleekydz86.aibackoffice.operation.application.SlotFilter
import com.sleekydz86.aibackoffice.operation.domain.SlotStatus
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
import org.springframework.data.domain.Sort
import org.springframework.format.annotation.DateTimeFormat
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
    name = "편성",
    description = "채널 목록과 채널별 편성표를 보고, 편성 초안을 만들고, 게시와 게시 되돌리기와 취소를 합니다. " +
        "같은 채널 시간 겹침, 숨긴 작품, 채널 등급의 밤 시간대 제한 같은 편성 규칙을 서버가 검사합니다. " +
        "게시, 게시 되돌리기, 취소와 시작까지 두 시간이 안 남은 초안은 승인을 거친 서비스 호출로만 실행됩니다.",
)
@RestController
@RequestMapping("/api/operation")
class ScheduleController(private val scheduleService: ScheduleService) {

    @Operation(
        summary = "채널 목록 조회",
        description = "편성할 수 있는 채널 전체를 채널 번호 순서로 돌려줍니다. 편성표 화면에서 채널을 고를 때 씁니다. " +
            "필요한 권한은 schedule:read 입니다. 담당 채널과 관계없이 모든 채널을 돌려줍니다. " +
            "각 채널의 minRatingAfter22 값은 그 등급 이상 작품을 밤 10시부터 새벽 6시 사이에만 편성할 수 있다는 뜻입니다. " +
            "조회만 하므로 상태를 바꾸지 않고 감사 기록도 남기지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "채널 목록을 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:read 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/channels")
    @PreAuthorize("@ss.hasPermission('schedule:read')")
    fun channels(): List<ChannelView> = scheduleService.channels(SecurityFrameworkUtils.loginUser())

    @Operation(
        summary = "편성 목록 조회",
        description = "편성표를 조건에 맞춰 나눠서 돌려줍니다. 편성표 화면의 목록에 씁니다. " +
            "필요한 권한은 schedule:read 입니다. " +
            "channelCode 를 주면 그 채널이 내 담당 채널이어야 하고, 아니면 SCOPE_DENIED 로 거절합니다. " +
            "channelCode 를 주지 않으면 내 담당 채널의 편성만 돌려주고, 담당 채널이 하나도 없으면 빈 목록을 돌려줍니다. " +
            "없는 채널 코드를 주면 빈 목록을 돌려줍니다. 취소된 편성도 status 조건을 주지 않으면 함께 나옵니다. " +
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
                description = "정렬 기준입니다. startAt, endAt, createdAt, id 중 하나입니다. 주지 않거나 다른 값이면 startAt 오름차순으로 정렬합니다.",
                example = "startAt",
                schema = Schema(type = "string", allowableValues = ["startAt", "endAt", "createdAt", "id"]),
            ),
            Parameter(
                name = "_order",
                `in` = ParameterIn.QUERY,
                description = "정렬 방향입니다. asc 면 오름차순이고, 그 밖의 값이거나 비우면 내림차순입니다. _sort 가 올바를 때만 씁니다.",
                example = "asc",
                schema = Schema(type = "string", allowableValues = ["asc", "desc"]),
            ),
        ],
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "편성 목록을 돌려줍니다.",
                headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 편성 건수입니다.", schema = Schema(type = "integer"))],
            ),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED from, to 의 시각 형식이 틀리거나 status 가 정해진 값이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:read 권한이 없으면 납니다. SCOPE_DENIED channelCode 로 준 채널이 내 담당 채널이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/schedule-slots")
    @PreAuthorize("@ss.hasPermission('schedule:read')")
    fun slots(
        @Parameter(description = "채널 코드입니다. 앞뒤 공백을 지우고 대문자로 바꿔 찾습니다. 시드 채널은 TVN, OCN, JTBC, MNET 입니다. 비우면 내 담당 채널 전체를 봅니다.", example = "TVN")
        @RequestParam(required = false) channelCode: String?,
        @Parameter(
            description = "이 시각 뒤에 끝나는 편성만 봅니다. 시간대가 붙은 시각으로 보내고 서울 시각으로 바꿔 비교합니다. 주소에 넣을 때 + 기호는 %2B 로 바꿔 보내야 합니다.",
            example = "2026-12-05T00:00:00+09:00",
        )
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) from: OffsetDateTime?,
        @Parameter(
            description = "이 시각 전에 시작하는 편성만 봅니다. 시간대가 붙은 시각으로 보내고 서울 시각으로 바꿔 비교합니다. 주소에 넣을 때 + 기호는 %2B 로 바꿔 보내야 합니다.",
            example = "2026-12-06T00:00:00+09:00",
        )
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) to: OffsetDateTime?,
        @Parameter(description = "편성 상태입니다. DRAFT 는 초안, PUBLISHED 는 게시됨, CANCELED 는 취소됨입니다. 비우면 모든 상태를 봅니다.", example = "DRAFT")
        @RequestParam(required = false) status: SlotStatus?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<ScheduleSlotView>> {
        val page = scheduleService.slots(
            SecurityFrameworkUtils.loginUser(),
            SlotFilter(channelCode, from, to, status),
            query.toPageable(SORTABLE, DEFAULT_SORT),
        )
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "편성 충돌 미리 확인",
        description = "편성 초안을 만들거나 게시하기 전에 어떤 규칙에 걸리는지 미리 확인합니다. 아무것도 저장하지 않고 걸리는 규칙 목록만 돌려줍니다. " +
            "필요한 권한은 schedule:read 이고, 채널이 내 담당 채널이어야 합니다. " +
            "검사하는 규칙은 세 가지입니다. " +
            "첫째 TIME_OVERLAP 은 같은 채널에서 취소되지 않은 다른 편성과 시간이 겹치는 경우이며 겹치는 편성마다 하나씩 나옵니다. " +
            "둘째 CONTENT_HIDDEN 은 노출 상태에서 숨김 처리된 작품인 경우입니다. " +
            "셋째 RATING_TIME_BAND 는 작품 등급이 채널의 minRatingAfter22 등급 이상인데 편성 시간이 서울 시각 밤 10시부터 새벽 6시 사이 안에 다 들어가지 않는 경우입니다. " +
            "contentRating 을 비우면 등급 규칙은 검사하지 않습니다. 이미 있는 편성을 다시 검사할 때는 excludeSlotId 로 자기 자신을 빼야 합니다. " +
            "지난 시각인지와 승인 필요 여부는 여기서 보지 않습니다. 걸리는 규칙이 없으면 빈 목록을 돌려줍니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "걸리는 규칙 목록을 돌려줍니다. 비어 있으면 편성할 수 있는 시간입니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 필수 값이 빠졌거나 형식이 틀리거나, contentId 가 1 보다 작거나, contentRating 이 ALL, 12, 15, 19 가 아니거나, " +
                    "endAt 이 startAt 보다 늦지 않거나, 편성 길이가 24시간을 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:read 권한이 없으면 납니다. SCOPE_DENIED 채널이 내 담당 채널이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND channelCode 에 맞는 채널이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/schedule-slots/conflicts")
    @PreAuthorize("@ss.hasPermission('schedule:read')")
    fun conflicts(
        @Parameter(description = "채널 코드입니다. 앞뒤 공백을 지우고 대문자로 바꿔 찾습니다. 시드 채널은 TVN, OCN, JTBC, MNET 입니다.", example = "TVN", required = true)
        @RequestParam channelCode: String,
        @Parameter(description = "편성할 작품 번호입니다. 1 이상이어야 합니다.", example = "2", required = true)
        @RequestParam contentId: Long,
        @Parameter(
            description = "작품 관람 등급입니다. ALL, 12, 15, 19 중 하나입니다. ALL 은 전체 관람가, 12 는 12세 이상, 15 는 15세 이상, 19 는 19세 이상입니다. 비우면 등급 규칙을 검사하지 않습니다.",
            example = "15",
            schema = Schema(type = "string", allowableValues = ["ALL", "12", "15", "19"]),
        )
        @RequestParam(required = false) contentRating: String?,
        @Parameter(
            description = "편성 시작 시각입니다. 시간대가 붙은 시각으로 보내고 서울 시각으로 바꿔 검사합니다. 주소에 넣을 때 + 기호는 %2B 로 바꿔 보내야 합니다.",
            example = "2026-12-05T21:00:00+09:00",
            required = true,
        )
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) startAt: OffsetDateTime,
        @Parameter(
            description = "편성 끝 시각입니다. 시작 시각보다 늦어야 하고 시작부터 24시간을 넘을 수 없습니다. 주소에 넣을 때 + 기호는 %2B 로 바꿔 보내야 합니다.",
            example = "2026-12-05T23:00:00+09:00",
            required = true,
        )
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) endAt: OffsetDateTime,
        @Parameter(description = "시간 겹침 검사에서 뺄 편성 번호입니다. 이미 있는 편성을 다시 검사할 때 자기 번호를 넣습니다.", example = "2")
        @RequestParam(required = false) excludeSlotId: Long?,
    ): List<ConflictView> = scheduleService.conflicts(
        SecurityFrameworkUtils.loginUser(),
        ConflictQuery(channelCode, contentId, contentRating, startAt, endAt, excludeSlotId),
    )

    @Operation(
        summary = "편성 한 건 조회",
        description = "편성 번호로 편성 한 건을 돌려줍니다. 편성 상세 화면에서 씁니다. " +
            "필요한 권한은 schedule:read 이고, 그 편성의 채널이 내 담당 채널이어야 합니다. 조회만 하므로 상태를 바꾸지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "편성 한 건을 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED slotId 가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:read 권한이 없으면 납니다. SCOPE_DENIED 편성의 채널이 내 담당 채널이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 편성이나 그 편성의 채널을 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/schedule-slots/{slotId}")
    @PreAuthorize("@ss.hasPermission('schedule:read')")
    fun slot(
        @Parameter(description = "편성 번호입니다.", example = "2", required = true)
        @PathVariable slotId: Long,
    ): ScheduleSlotView =
        scheduleService.slot(SecurityFrameworkUtils.loginUser(), slotId)

    @Operation(
        summary = "편성 초안 만들기",
        description = "채널에 작품 편성 초안을 새로 만듭니다. 만든 편성은 DRAFT 상태이고, 게시는 따로 승인을 거쳐 합니다. " +
            "필요한 권한은 schedule:draft 이고, 채널이 내 담당 채널이어야 합니다. " +
            "시작 시각은 지금보다 뒤여야 합니다. 시작까지 두 시간이 안 남은 초안은 승인이 필요하므로, " +
            "X-Approval-Id 머리글에 schedule_create_urgent_draft 툴로 승인된 번호를 넣고 서비스 토큰으로 불러야 하며, 실행 직전에 governance 에 승인 상태와 작품 번호를 다시 묻습니다. 두 시간 넘게 남았으면 승인 없이 사용자 토큰으로 만들 수 있습니다. " +
            "저장하기 전에 채널을 잠그고 편성 충돌 규칙을 검사합니다. 같은 채널에서 취소되지 않은 다른 편성과 시간이 겹치거나, 숨김 처리된 작품이거나, " +
            "작품 등급이 채널의 minRatingAfter22 등급 이상인데 밤 10시부터 새벽 6시 사이 안에 다 들어가지 않으면 CONFLICT 로 거절하고 걸린 규칙 설명을 모두 이어 붙여 알려 줍니다. " +
            "성공하면 schedule.draft.create 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 요청 본문을 다시 보내면 다시 만들지 않고 처음 성공 결과를 그대로 돌려줍니다. 이때 승인 번호는 비교하지 않습니다. " +
            "같은 키로 다른 본문을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다. 성공한 요청만 기록하므로 실패한 요청은 같은 키로 다시 보낼 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "만든 편성 초안을 돌려줍니다. 같은 멱등 키로 다시 보낸 요청이면 처음 결과를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED channelCode, contentId, startAt, endAt 중 빠진 값이 있거나, 본문을 읽을 수 없거나, contentId 가 1 보다 작거나, " +
                    "contentRating 이 ALL, 12, 15, 19 가 아니거나, endAt 이 startAt 보다 늦지 않거나, 편성 길이가 24시간을 넘거나, 이미 지난 시각이거나, 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:draft 권한이 없으면 납니다. SCOPE_DENIED 채널이 내 담당 채널이 아니면 납니다. " +
                    "APPROVAL_REQUIRED 시작까지 두 시간이 안 남았는데 X-Approval-Id 가 없거나 1 보다 작거나, 서비스 토큰이 아닌 토큰으로 부르거나, governance 에서 급한 초안 툴로 승인된 요청이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND channelCode 에 맞는 채널이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "CONFLICT 시간 겹침, 숨긴 작품, 채널 등급 시간대 규칙 중 하나라도 걸리면 납니다. 같은 멱등 키 요청이 동시에 들어와 기록이 겹쳐도 납니다.",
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
    @PostMapping("/schedule-slots")
    @PreAuthorize("@ss.hasPermission('schedule:draft')")
    fun createDraft(
        @RequestBody command: SlotDraftCommand,
        @Parameter(
            name = Headers.APPROVAL_ID,
            description = "승인된 요청 번호입니다. 시작까지 두 시간이 안 남은 초안을 만들 때만 필요하고, 1 이상이어야 하며 서비스 토큰으로 부를 때만 인정합니다. 넣으면 감사 기록에도 남습니다.",
            example = "42",
        )
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 요청이 두 번 실행되지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 실행합니다.",
            example = "7f3c2a10-5b1e-4c39-9a51-2d0b8e6f4a11",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): ScheduleSlotView = scheduleService.createDraft(SecurityFrameworkUtils.loginUser(), command, approvalId, idempotencyKey)

    @Operation(
        summary = "편성 게시",
        description = "초안 편성을 게시해 PUBLISHED 상태로 바꾸고 승인 번호를 편성에 남깁니다. " +
            "필요한 권한은 schedule:publish 입니다. 승인을 거친 실행으로만 할 수 있어서, X-Approval-Id 머리글에 1 이상의 승인 번호를 넣고 서비스 토큰으로 불러야 합니다. " +
            "사용자가 직접 부르면 APPROVAL_REQUIRED 로 거절합니다. 편성의 채널이 토큰의 담당 채널이어야 합니다. " +
            "DRAFT 상태에서만 게시할 수 있습니다. 같은 승인 번호로 이미 게시된 편성이면 아무것도 바꾸지 않고 지금 편성을 그대로 돌려줍니다. " +
            "게시하기 전에 채널을 잠그고 자기 자신을 뺀 나머지 편성과 다시 충돌 규칙을 검사합니다. 시간 겹침, 숨긴 작품, 채널 등급 시간대 규칙에 걸리면 CONFLICT 로 거절합니다. " +
            "성공하면 바뀌기 전과 후를 담아 schedule.publish 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 편성 번호와 승인 번호를 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 편성 번호나 승인 번호가 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "게시된 편성을 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED slotId 나 X-Approval-Id 가 숫자가 아니거나 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:publish 권한이 없으면 납니다. APPROVAL_REQUIRED X-Approval-Id 가 없거나 1 보다 작거나, 서비스 토큰이 아닌 토큰으로 부르면 납니다. " +
                    "SCOPE_DENIED 편성의 채널이 담당 채널이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 편성이나 그 편성의 채널을 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 초안이 아닌 편성을 게시하려 하면 납니다. CONFLICT 시간 겹침, 숨긴 작품, 채널 등급 시간대 규칙 중 하나라도 걸리거나, " +
                    "다른 요청이 먼저 같은 편성을 바꿨거나, 같은 멱등 키 요청이 동시에 들어오면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "422",
                description = "IDEMPOTENCY_MISMATCH 같은 멱등 키로 다른 편성 번호나 승인 번호, 또는 다른 작업의 요청을 보내면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 같은 멱등 키로 저장된 처음 결과가 비어 있거나 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/schedule-slots/{slotId}/publish")
    @PreAuthorize("@ss.hasPermission('schedule:publish')")
    fun publish(
        @Parameter(description = "게시할 편성 번호입니다.", example = "2", required = true)
        @PathVariable slotId: Long,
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
    ): ScheduleSlotView = scheduleService.publish(SecurityFrameworkUtils.loginUser(), slotId, approvalId, idempotencyKey)

    @Operation(
        summary = "편성 게시 되돌리기",
        description = "게시된 편성을 다시 DRAFT 상태로 되돌리고 승인 번호를 편성에 남깁니다. 이 주소가 unpublish 입니다. " +
            "필요한 권한은 schedule:publish 입니다. 승인을 거친 실행으로만 할 수 있어서, X-Approval-Id 머리글에 1 이상의 승인 번호를 넣고 서비스 토큰으로 불러야 합니다. " +
            "편성의 채널이 토큰의 담당 채널이어야 합니다. " +
            "PUBLISHED 상태에서만 되돌릴 수 있습니다. 같은 승인 번호로 이미 초안으로 되돌린 편성이면 아무것도 바꾸지 않고 지금 편성을 그대로 돌려줍니다. " +
            "충돌 규칙은 다시 검사하지 않습니다. 성공하면 바뀌기 전과 후를 담아 schedule.unpublish 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 편성 번호와 승인 번호를 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 편성 번호나 승인 번호가 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "초안으로 되돌린 편성을 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED slotId 나 X-Approval-Id 가 숫자가 아니거나 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:publish 권한이 없으면 납니다. APPROVAL_REQUIRED X-Approval-Id 가 없거나 1 보다 작거나, 서비스 토큰이 아닌 토큰으로 부르면 납니다. " +
                    "SCOPE_DENIED 편성의 채널이 담당 채널이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 편성이나 그 편성의 채널을 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 게시된 편성이 아니면 납니다. CONFLICT 다른 요청이 먼저 같은 편성을 바꿨거나, 같은 멱등 키 요청이 동시에 들어오면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "422",
                description = "IDEMPOTENCY_MISMATCH 같은 멱등 키로 다른 편성 번호나 승인 번호, 또는 다른 작업의 요청을 보내면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 같은 멱등 키로 저장된 처음 결과가 비어 있거나 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/schedule-slots/{slotId}/unpublish")
    @PreAuthorize("@ss.hasPermission('schedule:publish')")
    fun unpublish(
        @Parameter(description = "초안으로 되돌릴 편성 번호입니다.", example = "1", required = true)
        @PathVariable slotId: Long,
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
    ): ScheduleSlotView = scheduleService.unpublish(SecurityFrameworkUtils.loginUser(), slotId, approvalId, idempotencyKey)

    @Operation(
        summary = "편성 취소",
        description = "편성을 CANCELED 상태로 바꾸고 승인 번호를 편성에 남깁니다. 초안과 게시된 편성 모두 취소할 수 있습니다. 취소된 편성은 시간 겹침 검사에서 빠집니다. " +
            "필요한 권한은 schedule:publish 입니다. 승인을 거친 실행으로만 할 수 있어서, X-Approval-Id 머리글에 1 이상의 승인 번호를 넣고 서비스 토큰으로 불러야 합니다. " +
            "편성의 채널이 토큰의 담당 채널이어야 합니다. " +
            "같은 승인 번호로 이미 취소된 편성이면 아무것도 바꾸지 않고 지금 편성을 그대로 돌려줍니다. 다른 승인 번호로 이미 취소된 편성이면 INVALID_STATE 로 거절합니다. " +
            "성공하면 바뀌기 전과 후를 담아 schedule.cancel 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 편성 번호와 승인 번호를 다시 보내면 다시 실행하지 않고 처음 성공 결과를 그대로 돌려줍니다. " +
            "같은 키로 편성 번호나 승인 번호가 다른 요청을 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "취소된 편성을 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED slotId 나 X-Approval-Id 가 숫자가 아니거나 멱등 키가 64자를 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED schedule:publish 권한이 없으면 납니다. APPROVAL_REQUIRED X-Approval-Id 가 없거나 1 보다 작거나, 서비스 토큰이 아닌 토큰으로 부르면 납니다. " +
                    "SCOPE_DENIED 편성의 채널이 담당 채널이 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 편성이나 그 편성의 채널을 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 이미 취소된 편성이면 납니다. CONFLICT 다른 요청이 먼저 같은 편성을 바꿨거나, 같은 멱등 키 요청이 동시에 들어오면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "422",
                description = "IDEMPOTENCY_MISMATCH 같은 멱등 키로 다른 편성 번호나 승인 번호, 또는 다른 작업의 요청을 보내면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 같은 멱등 키로 저장된 처음 결과가 비어 있거나 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/schedule-slots/{slotId}/cancel")
    @PreAuthorize("@ss.hasPermission('schedule:publish')")
    fun cancel(
        @Parameter(description = "취소할 편성 번호입니다.", example = "2", required = true)
        @PathVariable slotId: Long,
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
    ): ScheduleSlotView = scheduleService.cancel(SecurityFrameworkUtils.loginUser(), slotId, approvalId, idempotencyKey)

    companion object {
        private val SORTABLE = setOf("startAt", "endAt", "createdAt", "id")
        private val DEFAULT_SORT: Sort = Sort.by(Sort.Direction.ASC, "startAt")
    }
}
