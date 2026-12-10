package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ApprovalDailyCount
import com.sleekydz86.aibackoffice.governance.domain.ApprovalRequest
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatusCount
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatus
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ApprovalMapper {

    fun insert(@Param("row") request: ApprovalRequest, @Param("key") key: GeneratedKey): Int

    fun selectById(@Param("id") id: Long): ApprovalRequest?

    fun selectByIdempotencyKey(@Param("key") key: String): ApprovalRequest?

    fun selectList(
        @Param("status") status: ApprovalStatus?,
        @Param("requesterId") requesterId: String?,
        @Param("keyword") keyword: String?,
        @Param("ascending") ascending: Boolean,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<ApprovalRequest>

    fun count(@Param("status") status: ApprovalStatus?, @Param("requesterId") requesterId: String?, @Param("keyword") keyword: String?): Long

    fun decide(
        @Param("id") id: Long,
        @Param("from") from: ApprovalStatus,
        @Param("to") to: ApprovalStatus,
        @Param("approverId") approverId: String?,
        @Param("comment") comment: String?,
        @Param("at") at: LocalDateTime,
    ): Int

    fun finish(
        @Param("id") id: Long,
        @Param("from") from: ApprovalStatus,
        @Param("to") to: ApprovalStatus,
        @Param("result") resultJson: String,
    ): Int

    fun selectExpiredIds(
        @Param("status") status: ApprovalStatus,
        @Param("now") now: LocalDateTime,
        @Param("limit") limit: Int,
    ): List<Long>

    fun countByStatus(@Param("requesterId") requesterId: String?): List<ApprovalStatusCount>

    fun dailyCounts(@Param("requesterId") requesterId: String?, @Param("from") from: LocalDateTime): List<ApprovalDailyCount>
}
