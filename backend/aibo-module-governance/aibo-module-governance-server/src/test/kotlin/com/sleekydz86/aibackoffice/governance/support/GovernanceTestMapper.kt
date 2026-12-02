package com.sleekydz86.aibackoffice.governance.support

import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

data class FindingState(val issueId: Long?, val foundCount: Int)

class TestKey {
    var id: Long? = null
}

@Mapper
interface GovernanceTestMapper {

    fun selectApprovalStatus(@Param("id") id: Long): String?

    fun selectApprovalExpiresAt(@Param("id") id: Long): LocalDateTime?

    fun updateApprovalExpiresAt(@Param("id") id: Long, @Param("expiresAt") expiresAt: LocalDateTime): Int

    fun countOutboxByAction(@Param("action") action: String, @Param("resourceId") resourceId: String): Long

    fun insertApproval(
        @Param("key") key: TestKey,
        @Param("status") status: String,
        @Param("requesterId") requesterId: String,
        @Param("decidedAt") decidedAt: LocalDateTime?,
        @Param("expiresAt") expiresAt: LocalDateTime,
        @Param("idempotencyKey") idempotencyKey: String,
    ): Int

    fun insertNotification(
        @Param("kind") kind: String,
        @Param("recipientId") recipientId: String,
        @Param("resourceId") resourceId: String,
    ): Int

    fun selectFinding(@Param("checkCode") checkCode: String, @Param("targetKey") targetKey: String): FindingState?

    fun selectApprovalRows(): List<String>

    fun selectNotificationRows(): List<String>

    fun insertAuditLog(@Param("key") key: TestKey): Int

    fun updateAuditLogReason(@Param("id") id: Long): Int

    fun deleteAuditLog(@Param("id") id: Long): Int

    fun countAuditLog(@Param("id") id: Long): Long
}
