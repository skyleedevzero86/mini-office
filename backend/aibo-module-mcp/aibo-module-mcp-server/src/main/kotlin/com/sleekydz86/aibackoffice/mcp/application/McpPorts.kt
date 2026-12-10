package com.sleekydz86.aibackoffice.mcp.application

import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.mcp.domain.ToolPolicy
import java.time.LocalDateTime

interface ToolPolicySource {
    fun all(): List<ToolPolicy>

    fun find(toolName: String): ToolPolicy? = all().firstOrNull { it.toolName == toolName }
}

data class ApprovalDraft(
    val toolName: String,
    val arguments: Map<String, Any?>,
    val reason: String?,
    val scopeChannel: String?,
    val conversationId: String?,
    val idempotencyKey: String?,
)

interface ApprovalGateway {
    fun request(user: LoginUser, draft: ApprovalDraft): ApprovalResponse
}

sealed interface LedgerEntry {
    data object Started : LedgerEntry

    data object Running : LedgerEntry

    data class Done(val resultJson: String) : LedgerEntry
}

interface ExecutionLedger {
    fun begin(approvalId: Long): LedgerEntry

    fun finish(approvalId: Long, resultJson: String)
}

data class CallMeta(
    val conversationId: String? = null,
    val idempotencyKey: String? = null,
)

data class ChangeRecord(
    val id: Long?,
    val approvalId: Long?,
    val toolName: String,
    val targetType: String,
    val targetId: String,
    val scopeChannel: String?,
    val requiredPermission: String,
    val beforeValue: Map<String, Any?>?,
    val afterValue: Map<String, Any?>,
    val changedBy: String,
    val revertedByApprovalId: Long? = null,
    val revertedAt: LocalDateTime? = null,
    val createdAt: LocalDateTime? = null,
) {
    val reverted: Boolean get() = revertedByApprovalId != null

    fun requireId(): Long = id ?: throw IllegalStateException("저장되지 않은 변경 기록입니다.")
}

interface ChangeRecordStore {
    fun save(record: ChangeRecord): Long

    fun find(id: Long): ChangeRecord?

    fun markReverted(id: Long, revertApprovalId: Long, at: LocalDateTime): Boolean
}
