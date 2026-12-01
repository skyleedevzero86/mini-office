package com.sleekydz86.aibackoffice.governance.domain

import java.time.LocalDateTime

enum class ConsistencyCheck(val action: String) {
    APPROVAL_STUCK("consistency.approval_stuck"),
    EXPIRED_UNNOTIFIED("consistency.expired_unnotified"),
}

data class ConsistencyFinding(
    val id: Long,
    val checkCode: String,
    val targetKey: String,
    val issueId: Long?,
    val foundCount: Int,
)

data class InconsistentApproval(
    val id: Long,
    val toolName: String,
    val status: String,
    val requesterId: String,
    val scopeChannel: String?,
    val decidedAt: LocalDateTime?,
    val expiresAt: LocalDateTime,
)
