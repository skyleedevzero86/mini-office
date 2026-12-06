package com.sleekydz86.aibackoffice.governance.api

import io.swagger.v3.oas.annotations.media.Schema
import java.time.OffsetDateTime
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.service.annotation.GetExchange
import org.springframework.web.service.annotation.HttpExchange
import org.springframework.web.service.annotation.PostExchange

@HttpExchange("/internal/governance")
interface GovernanceInternalApi {

    @PostExchange("/approvals")
    fun requestApproval(@RequestBody request: ApprovalCreateRequest): ApprovalResponse

    @GetExchange("/approvals/{approvalId}")
    fun approval(@PathVariable approvalId: Long): ApprovalResponse

    @GetExchange("/tool-policies")
    fun toolPolicies(): List<ToolPolicyResponse>
}

data class ApprovalCreateRequest(
    val toolName: String,
    val arguments: Map<String, Any?>,
    val reason: String?,
    val requesterType: String = "AGENT",
    val requesterName: String? = null,
    val conversationId: String? = null,
    val scopeChannel: String? = null,
    val idempotencyKey: String? = null,
)

@Schema(description = "승인 요청 한 건입니다. 위험한 툴을 실행하기 전에 올린 요청과 그 결정, 실행 결과를 담습니다.")
data class ApprovalResponse(
    @field:Schema(description = "승인 요청 번호입니다.", example = "42")
    val id: Long,
    @field:Schema(description = "승인을 받아 실행할 툴 이름입니다.", example = "schedule_publish_slot")
    val toolName: String,
    @field:Schema(description = "툴에 넘길 인자입니다. 승인 뒤 이 값 그대로 실행합니다. 값이 없으면 빈 객체입니다.", example = "{\"slotId\":42,\"channelCode\":\"TVN\"}")
    val arguments: Map<String, Any?>,
    @field:Schema(
        description = "요청을 올릴 때의 툴 위험도입니다. READ 는 읽기만, WRITE_LOW 는 바로 실행되는 쓰기, WRITE_HIGH 는 승인을 거쳐야 하는 쓰기입니다. 승인 요청은 WRITE_HIGH 툴만 만들 수 있어서 보통 WRITE_HIGH 입니다.",
        example = "WRITE_HIGH",
        allowableValues = ["READ", "WRITE_LOW", "WRITE_HIGH"],
    )
    val riskLevel: String,
    @field:Schema(description = "요청한 사람의 사용자 번호입니다. 에이전트가 올린 요청이면 에이전트가 대신 일한 사람의 번호입니다.", example = "3")
    val requesterId: String,
    @field:Schema(description = "요청한 사람 이름입니다. 모르면 비어 있습니다.", example = "김운영", nullable = true)
    val requesterName: String?,
    @field:Schema(
        description = "요청을 올린 쪽입니다. HUMAN 은 사람이 화면에서 직접 올린 요청, AGENT 는 에이전트가 사람 대신 올린 요청입니다.",
        example = "HUMAN",
        allowableValues = ["HUMAN", "AGENT"],
    )
    val requesterType: String,
    @field:Schema(description = "요청이 나온 에이전트 대화 번호입니다. 없으면 비어 있습니다.", example = "conv-20261202-0001", nullable = true)
    val conversationId: String?,
    @field:Schema(description = "요청한 사람이 적은 이유입니다. 없으면 비어 있습니다.", example = "주말 특집 편성을 확정하려고 합니다.", nullable = true)
    val reason: String?,
    @field:Schema(description = "요청 대상 채널 코드입니다. 이 값이 있으면 이 채널을 맡은 승인자만 결정할 수 있습니다. 채널과 상관없는 요청이면 비어 있습니다.", example = "TVN", nullable = true)
    val scopeChannel: String?,
    @field:Schema(
        description = "승인 요청 상태입니다. PENDING 은 결정을 기다리는 중, APPROVED 는 승인되어 실행하는 중, REJECTED 는 반려됨, EXPIRED 는 기다리는 시간이 지나 만료됨, EXECUTED 는 승인 뒤 실행에 성공함, FAILED 는 승인 뒤 실행에 실패함을 뜻합니다.",
        example = "EXECUTED",
        allowableValues = ["PENDING", "APPROVED", "REJECTED", "EXPIRED", "EXECUTED", "FAILED"],
    )
    val status: String,
    @field:Schema(description = "승인하거나 반려한 사람의 사용자 번호입니다. 아직 결정 전이거나 만료되었으면 비어 있습니다.", example = "7", nullable = true)
    val approverId: String?,
    @field:Schema(description = "승인 의견이나 반려 이유입니다. 반려할 때는 항상 들어 있습니다.", example = "확인했습니다. 진행하세요.", nullable = true)
    val decisionComment: String?,
    @field:Schema(description = "승인, 반려, 만료가 정해진 시각입니다. 서울 시간 기준입니다. 결정 전이면 비어 있습니다.", example = "2026-12-02T15:10:00+09:00", nullable = true)
    val decidedAt: OffsetDateTime?,
    @field:Schema(description = "이 시각까지 결정하지 않으면 만료됩니다. 서울 시간 기준입니다.", example = "2026-12-03T15:00:00+09:00")
    val expiresAt: OffsetDateTime,
    @field:Schema(
        description = "승인 뒤 mcp-server 가 툴을 실행한 결과입니다. 성공하면 ok 가 true 이고, 실패하면 ok 가 false 이며 code 와 message 에 이유가 들어 있습니다. 아직 실행 전이면 비어 있습니다.",
        example = "{\"ok\":true,\"code\":\"OK\",\"message\":\"편성을 게시했습니다.\"}",
        nullable = true,
    )
    val result: Map<String, Any?>?,
    @field:Schema(description = "요청을 올릴 때의 추적 번호입니다. 감사 기록 검색에 쓸 수 있습니다.", example = "3f9a1c2b7d4e4f0a9b8c6d5e4f3a2b1c", nullable = true)
    val traceId: String?,
    @field:Schema(description = "요청을 올린 시각입니다. 서울 시간 기준입니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
)

@Schema(description = "툴 하나의 실행 정책입니다. 위험도, 필요한 권한, 사용 여부, 승인 대기 시간을 담습니다.")
data class ToolPolicyResponse(
    @field:Schema(description = "툴 이름입니다.", example = "schedule_publish_slot")
    val toolName: String,
    @field:Schema(
        description = "툴이 속한 업무 묶음입니다. content 는 작품 정보, schedule 은 편성, issue 는 이슈와 노출, governance 는 승인과 감사입니다.",
        example = "schedule",
        allowableValues = ["content", "schedule", "issue", "governance"],
    )
    val domain: String,
    @field:Schema(
        description = "툴 위험도입니다. READ 는 읽기만 해서 바로 실행되고, WRITE_LOW 는 쓰기지만 바로 실행되고, WRITE_HIGH 는 승인 요청을 거쳐야 실행됩니다.",
        example = "WRITE_HIGH",
        allowableValues = ["READ", "WRITE_LOW", "WRITE_HIGH"],
    )
    val riskLevel: String,
    @field:Schema(
        description = "툴을 쓰는 데 필요한 권한 코드입니다. approval:read:self 는 실제 권한이 아니고 누구나 쓸 수 있다는 뜻입니다.",
        example = "schedule:publish",
        allowableValues = [
            "content:read", "content:write", "schedule:read", "schedule:draft", "schedule:publish", "issue:read",
            "issue:write", "exposure:write", "approval:decide", "audit:read", "policy:write", "approval:read:self",
        ],
    )
    val requiredPermission: String,
    @field:Schema(description = "툴을 쓸 수 있는지 여부입니다. false 면 새 승인 요청도 실행도 막힙니다.", example = "true")
    val enabled: Boolean,
    @field:Schema(description = "승인 요청이 결정을 기다리는 분 단위 시간입니다. 0 이면 서버 기본값인 1440분, 곧 하루를 씁니다. 0부터 10080까지입니다.", example = "1440", minimum = "0", maximum = "10080")
    val approvalTtlMinutes: Int,
    @field:Schema(description = "정책을 마지막으로 바꾼 시각입니다. 서울 시간 기준입니다.", example = "2026-12-02T15:00:00+09:00")
    val updatedAt: OffsetDateTime,
)

data class ApprovalExecuteRequest(
    val approvalId: Long,
    val toolName: String,
    val arguments: Map<String, Any?>,
    val idempotencyKey: String,
)
