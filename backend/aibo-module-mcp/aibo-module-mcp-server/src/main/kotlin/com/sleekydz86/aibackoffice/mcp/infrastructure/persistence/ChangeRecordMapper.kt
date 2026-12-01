package com.sleekydz86.aibackoffice.mcp.infrastructure.persistence

import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

data class ChangeRecordRow(
    val id: Long?,
    val approvalId: Long?,
    val toolName: String,
    val targetType: String,
    val targetId: String,
    val scopeChannel: String?,
    val requiredPermission: String,
    val beforeJson: String?,
    val afterJson: String,
    val changedBy: String,
    val revertedByApprovalId: Long?,
    val revertedAt: LocalDateTime?,
    val createdAt: LocalDateTime?,
)

class GeneratedKey {
    var id: Long? = null
}

@Mapper
interface ChangeRecordMapper {

    fun insert(@Param("row") row: ChangeRecordRow, @Param("key") key: GeneratedKey): Int

    fun selectById(@Param("id") id: Long): ChangeRecordRow?

    fun markReverted(
        @Param("id") id: Long,
        @Param("revertApprovalId") revertApprovalId: Long,
        @Param("at") at: LocalDateTime,
    ): Int
}
