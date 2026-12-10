package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.governance.api.ToolPolicyResponse
import com.sleekydz86.aibackoffice.governance.domain.ApprovalRequest
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatus
import com.sleekydz86.aibackoffice.governance.domain.ToolPolicy
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime
import java.time.OffsetDateTime
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.json.JsonMapper

@Schema(description = "툴 정책 변경 요청입니다. 보낸 항목만 바꾸고, 빠진 항목은 지금 값을 그대로 둡니다.")
data class ToolPolicyUpdateCommand(
    @field:Schema(
        description = "바꿀 위험도입니다. 앞뒤 공백을 빼고 대소문자 구분 없이 받습니다. READ 는 읽기만, WRITE_LOW 는 바로 실행되는 쓰기, WRITE_HIGH 는 승인을 거쳐야 하는 쓰기입니다. 다른 값이면 VALIDATION_FAILED 로 거절합니다.",
        example = "WRITE_HIGH",
        allowableValues = ["READ", "WRITE_LOW", "WRITE_HIGH"],
        nullable = true,
    )
    val riskLevel: String? = null,
    @field:Schema(
        description = "바꿀 필요 권한 코드입니다. 앞뒤 공백을 뺀 뒤 아래 값과 정확히 같아야 하며, 없는 코드면 VALIDATION_FAILED 로 거절합니다. approval:read:self 는 누구나 쓸 수 있다는 뜻입니다.",
        example = "schedule:publish",
        allowableValues = [
            "content:read", "content:write", "schedule:read", "schedule:draft", "schedule:publish", "issue:read",
            "issue:write", "exposure:write", "approval:decide", "audit:read", "policy:write", "approval:read:self",
        ],
        nullable = true,
    )
    val requiredPermission: String? = null,
    @field:Schema(description = "툴 사용 여부입니다. false 로 끄면 새 승인 요청과 승인 뒤 실행이 TOOL_DISABLED 로 막힙니다.", example = "true", nullable = true)
    val enabled: Boolean? = null,
    @field:Schema(
        description = "승인 대기 시간을 분 단위로 정합니다. 0부터 10080까지이며, 0 이면 서버 기본값인 1440분을 씁니다. 범위를 벗어나면 VALIDATION_FAILED 로 거절합니다.",
        example = "1440",
        minimum = "0",
        maximum = "10080",
        nullable = true,
    )
    val approvalTtlMinutes: Int? = null,
)

@Schema(description = "사람이 화면에서 직접 올리는 승인 요청입니다.")
data class ApprovalSubmitCommand(
    @field:Schema(
        description = "승인을 받아 실행할 툴 이름입니다. 위험도가 WRITE_HIGH 인 툴만 받습니다. 비어 있으면 VALIDATION_FAILED 로 거절합니다.",
        example = "schedule_publish_slot",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val toolName: String? = null,
    @field:Schema(
        description = "툴에 넘길 인자입니다. channelCode 가 들어 있으면 대문자로 바꾸어 요청 대상 채널로 삼고, 요청한 사람이 그 채널을 맡고 있어야 합니다. 빠지면 빈 객체로 봅니다.",
        example = "{\"slotId\":42,\"channelCode\":\"TVN\"}",
        nullable = true,
    )
    val arguments: Map<String, Any?>? = null,
    @field:Schema(description = "요청 이유입니다. 앞뒤 공백을 빼고 2000자까지 받습니다.", example = "주말 특집 편성을 확정하려고 합니다.", maxLength = 2000, nullable = true)
    val reason: String? = null,
    @field:Schema(description = "요청이 나온 에이전트 대화 번호입니다. 화면에서 직접 올리면 보통 비워 둡니다.", example = "conv-20261202-0001", nullable = true)
    val conversationId: String? = null,
)

@Schema(description = "승인이나 반려 결정에 붙이는 의견입니다.")
data class ApprovalDecisionCommand(
    @field:Schema(
        description = "결정 의견입니다. 승인할 때는 비워도 되고, 반려할 때는 꼭 적어야 하며 비어 있으면 VALIDATION_FAILED 로 거절합니다. 앞뒤 공백을 빼고 2000자까지 받습니다.",
        example = "편성 시간이 겹쳐서 반려합니다.",
        maxLength = 2000,
        nullable = true,
    )
    val comment: String? = null,
)

data class ApprovalFilter(val status: ApprovalStatus? = null, val mine: Boolean = false, val keyword: String? = null)

data class ApprovalDailyPoint(val date: java.time.LocalDate, val requested: Long, val approved: Long, val rejected: Long)

data class ApprovalStats(val byStatus: Map<String, Long>, val daily: List<ApprovalDailyPoint>)

data class ApprovalPage(val items: List<ApprovalResponse>, val total: Long)

object SeoulTime {
    fun toOffset(value: LocalDateTime): OffsetDateTime = value.atZone(Zones.SEOUL).toOffsetDateTime()
}

class GovernanceViews(private val jsonMapper: JsonMapper) {

    fun policy(policy: ToolPolicy): ToolPolicyResponse = ToolPolicyResponse(
        toolName = policy.toolName,
        domain = policy.domain,
        riskLevel = policy.riskLevel.name,
        requiredPermission = policy.requiredPermission,
        enabled = policy.enabled,
        approvalTtlMinutes = policy.approvalTtlMinutes,
        updatedAt = SeoulTime.toOffset(policy.updatedAt),
    )

    fun approval(request: ApprovalRequest): ApprovalResponse = ApprovalResponse(
        id = request.requireId(),
        toolName = request.toolName,
        arguments = readMap(request.argumentsJson) ?: emptyMap(),
        riskLevel = request.riskLevel.name,
        requesterId = request.requesterId,
        requesterName = request.requesterName,
        requesterType = request.requesterType.name,
        conversationId = request.conversationId,
        reason = request.reason,
        scopeChannel = request.scopeChannel,
        status = request.status.name,
        approverId = request.approverId,
        decisionComment = request.decisionComment,
        decidedAt = request.decidedAt?.let(SeoulTime::toOffset),
        expiresAt = SeoulTime.toOffset(request.expiresAt),
        result = readMap(request.resultJson),
        traceId = request.traceId,
        createdAt = SeoulTime.toOffset(request.createdAt),
    )

    fun write(value: Any?): String = jsonMapper.writeValueAsString(value)

    fun readMap(json: String?): Map<String, Any?>? =
        json?.let { jsonMapper.readValue(it, object : TypeReference<Map<String, Any?>>() {}) }
}
