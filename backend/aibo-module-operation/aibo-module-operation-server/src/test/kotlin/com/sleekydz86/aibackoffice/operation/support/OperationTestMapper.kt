package com.sleekydz86.aibackoffice.operation.support

import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

data class OutboxState(val status: String, val retryCount: Int, val nextRetryAt: LocalDateTime)

@Mapper
interface OperationTestMapper {

    fun deleteAuditOutbox(): Int

    fun selectOutboxId(@Param("action") action: String, @Param("resourceId") resourceId: String): Long?

    fun selectOutboxState(@Param("id") id: Long): OutboxState?

    fun updateOutboxNextRetryAt(@Param("id") id: Long, @Param("nextRetryAt") nextRetryAt: LocalDateTime): Int

    fun updateOutboxRetryCount(@Param("id") id: Long, @Param("retryCount") retryCount: Int): Int

    fun countSlotsById(@Param("id") id: Long): Long

    fun countSlotsByContentId(@Param("contentId") contentId: Long): Long

    fun selectSlotStatus(@Param("id") id: Long): String?

    fun countExposureByContentId(@Param("contentId") contentId: Long): Long

    fun insertHiddenExposure(
        @Param("contentId") contentId: Long,
        @Param("reason") reason: String,
        @Param("issueId") issueId: Long,
    ): Int
}
