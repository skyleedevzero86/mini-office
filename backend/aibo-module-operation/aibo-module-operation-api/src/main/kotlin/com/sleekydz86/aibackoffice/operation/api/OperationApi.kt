package com.sleekydz86.aibackoffice.operation.api

import com.sleekydz86.aibackoffice.common.Headers
import io.swagger.v3.oas.annotations.media.Schema
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.GetExchange
import org.springframework.web.service.annotation.HttpExchange
import org.springframework.web.service.annotation.PostExchange

@HttpExchange("/api/operation")
interface OperationApi {

    @GetExchange("/schedule-slots")
    fun slots(
        @RequestParam(required = false) channelCode: String?,
        @RequestParam(required = false) from: String?,
        @RequestParam(required = false) to: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam("_start") start: Int,
        @RequestParam("_end") end: Int,
    ): ResponseEntity<List<Map<String, Any?>>>

    @GetExchange("/schedule-slots/{slotId}")
    fun slot(@PathVariable slotId: Long): Map<String, Any?>

    @GetExchange("/schedule-slots/conflicts")
    fun conflicts(
        @RequestParam channelCode: String,
        @RequestParam contentId: Long,
        @RequestParam(required = false) contentRating: String?,
        @RequestParam startAt: String,
        @RequestParam endAt: String,
        @RequestParam(required = false) excludeSlotId: Long?,
    ): List<Map<String, Any?>>

    @PostExchange("/schedule-slots")
    fun createDraft(
        @RequestBody request: SlotDraftRequest,
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/schedule-slots/{slotId}/publish")
    fun publish(
        @PathVariable slotId: Long,
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/schedule-slots/{slotId}/unpublish")
    fun unpublish(
        @PathVariable slotId: Long,
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/schedule-slots/{slotId}/cancel")
    fun cancel(
        @PathVariable slotId: Long,
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @GetExchange("/issues")
    fun issues(
        @RequestParam(required = false) type: String?,
        @RequestParam(required = false) severity: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) contentId: Long?,
        @RequestParam(required = false) q: String?,
        @RequestParam("_start") start: Int,
        @RequestParam("_end") end: Int,
        @RequestParam(required = false) channelCode: String? = null,
    ): ResponseEntity<List<Map<String, Any?>>>

    @GetExchange("/issues/{issueId}")
    fun issue(@PathVariable issueId: Long): Map<String, Any?>

    @PostExchange("/issues")
    fun createIssue(
        @RequestBody request: IssueCreateRequest,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/issues/{issueId}/assign")
    fun assignIssue(
        @PathVariable issueId: Long,
        @RequestBody request: IssueAssignRequest,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/issues/{issueId}/comments")
    fun commentIssue(
        @PathVariable issueId: Long,
        @RequestBody request: IssueCommentRequest,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/issues/{issueId}/resolve")
    fun resolveIssue(
        @PathVariable issueId: Long,
        @RequestBody request: IssueResolveRequest,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @GetExchange("/exposures/{contentId}")
    fun exposure(@PathVariable contentId: Long): Map<String, Any?>

    @PostExchange("/exposures/{contentId}/hide")
    fun hide(
        @PathVariable contentId: Long,
        @RequestBody request: ExposureHideRequest,
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>

    @PostExchange("/exposures/{contentId}/restore")
    fun restore(
        @PathVariable contentId: Long,
        @RequestBody request: ExposureRestoreRequest,
        @RequestHeader(Headers.APPROVAL_ID, required = false) approvalId: Long?,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>
}

@Schema(description = "다른 서비스가 operation 서비스에 편성 초안을 만들어 달라고 보낼 때 쓰는 본문입니다.")
data class SlotDraftRequest(
    @field:Schema(
        description = "편성할 채널 코드입니다. 앞뒤 공백을 지우고 대문자로 바꿔 찾습니다. 담당 채널이어야 합니다. 시드 채널은 TVN, OCN, JTBC, MNET 입니다.",
        example = "TVN",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val channelCode: String,
    @field:Schema(description = "편성할 작품 번호입니다. 1 이상이어야 합니다.", example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
    val contentId: Long,
    @field:Schema(description = "편성할 회차 번호입니다. 작품 전체를 편성하면 비웁니다.", example = "1")
    val episodeId: Long?,
    @field:Schema(
        description = "작품 관람 등급입니다. ALL 은 전체 관람가, 12 는 12세 이상, 15 는 15세 이상, 19 는 19세 이상입니다. 비우면 등급 시간대 규칙을 검사하지 않습니다.",
        example = "15",
        allowableValues = ["ALL", "12", "15", "19"],
    )
    val contentRating: String?,
    @field:Schema(
        description = "편성 시작 시각입니다. 시간대가 붙은 시각 글자로 보냅니다. 지금보다 뒤여야 하고, 지금부터 두 시간이 안 남았으면 승인 번호와 서비스 토큰이 필요합니다.",
        example = "2026-12-05T21:00:00+09:00",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val startAt: String,
    @field:Schema(
        description = "편성 끝 시각입니다. 시간대가 붙은 시각 글자로 보냅니다. 시작 시각보다 늦어야 하고 시작부터 24시간을 넘을 수 없습니다.",
        example = "2026-12-05T23:00:00+09:00",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val endAt: String,
)

@Schema(description = "다른 서비스가 operation 서비스에 운영 이슈를 등록할 때 쓰는 본문입니다.")
data class IssueCreateRequest(
    @field:Schema(
        description = "이슈 유형입니다. PLAYBACK_ERROR 는 재생 오류, META_ERROR 는 메타데이터 오류, RIGHTS 는 방영 권리 문제, CONSISTENCY 는 서비스끼리 상태가 어긋난 문제입니다. " +
            "서비스끼리 부르는 내부 주소로 보낼 때는 CONSISTENCY 만 받습니다.",
        example = "CONSISTENCY",
        allowableValues = ["PLAYBACK_ERROR", "META_ERROR", "RIGHTS", "CONSISTENCY"],
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val type: String,
    @field:Schema(
        description = "심각도입니다. LOW 는 낮음, MEDIUM 은 보통, HIGH 는 높음, CRITICAL 은 매우 심각입니다.",
        example = "HIGH",
        allowableValues = ["LOW", "MEDIUM", "HIGH", "CRITICAL"],
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val severity: String,
    @field:Schema(description = "이슈가 걸린 작품 번호입니다. 주면 1 이상이어야 하고, 특정 작품과 관계없으면 비웁니다.", example = "1")
    val contentId: Long?,
    @field:Schema(
        description = "이슈 제목입니다. 비어 있으면 안 되고 200자를 넘을 수 없습니다.",
        example = "유체이탈자 숨김 승인이 실행되지 않고 멈춤",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val title: String,
    @field:Schema(
        description = "이슈 본문입니다. 비어 있으면 안 되고 10000자를 넘을 수 없습니다.",
        example = "승인된 숨김 요청이 한 시간 넘게 실행되지 않았습니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val description: String,
    @field:Schema(
        description = "이슈를 맡을 채널 코드입니다. 주면 요청한 사람이 맡은 채널이어야 하고, 비우면 모든 채널이 보는 공통 이슈가 됩니다.",
        example = "TVN",
    )
    val channelCode: String? = null,
)

@Schema(description = "다른 서비스가 이슈 담당자를 배정할 때 쓰는 본문입니다.")
data class IssueAssignRequest(
    @field:Schema(description = "배정할 담당자 사용자 번호입니다. 1 이상이어야 합니다.", example = "4", requiredMode = Schema.RequiredMode.REQUIRED)
    val assigneeId: Long,
)

@Schema(description = "다른 서비스가 이슈에 댓글을 달 때 쓰는 본문입니다.")
data class IssueCommentRequest(
    @field:Schema(
        description = "댓글 내용입니다. 비어 있으면 안 되고 10000자를 넘을 수 없습니다.",
        example = "재생 서버 기록을 확인하고 있습니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val body: String,
)

@Schema(description = "다른 서비스가 이슈를 해결할 때 쓰는 본문입니다.")
data class IssueResolveRequest(
    @field:Schema(
        description = "해결 내용입니다. 비어 있으면 안 되고 10000자를 넘을 수 없습니다.",
        example = "재생 서버 설정을 고쳐 정상 재생을 확인했습니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val resolution: String,
)

@Schema(description = "다른 서비스가 작품을 숨길 때 쓰는 본문입니다.")
data class ExposureHideRequest(
    @field:Schema(
        description = "숨기게 된 원인 이슈 번호입니다. 서버는 비어 있거나 1 보다 작으면 거절하고, 실제로 있는 이슈여야 합니다.",
        example = "1",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val issueId: Long?,
    @field:Schema(
        description = "숨기는 이유입니다. 비어 있으면 안 되고 500자를 넘을 수 없습니다.",
        example = "재생 오류가 고쳐질 때까지 숨깁니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val reason: String,
)

@Schema(description = "다른 서비스가 작품 숨김을 풀 때 쓰는 본문입니다.")
data class ExposureRestoreRequest(
    @field:Schema(
        description = "숨김을 푸는 이유입니다. 비어 있으면 안 되고 500자를 넘을 수 없습니다.",
        example = "재생 오류를 고쳐 다시 보여 줍니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val reason: String,
)
