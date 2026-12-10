package com.sleekydz86.aibackoffice.operation.support

import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

data class OutboxState(val status: String, val retryCount: Int, val nextRetryAt: LocalDateTime)

data class FindingState(val issueId: Long?, val foundCount: Int)

class TestKey {
    var id: Long? = null
}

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

    fun insertSlot(
        @Param("key") key: TestKey,
        @Param("channelCode") channelCode: String,
        @Param("contentId") contentId: Long,
        @Param("startAt") startAt: LocalDateTime,
        @Param("endAt") endAt: LocalDateTime,
        @Param("status") status: String,
    ): Int

    fun countIssues(@Param("type") type: String, @Param("contentId") contentId: Long): Long

    fun selectFinding(@Param("checkCode") checkCode: String, @Param("targetKey") targetKey: String): FindingState?

    fun countOutboxByAction(@Param("action") action: String, @Param("resourceId") resourceId: String): Long

    fun selectSlotRows(): List<String>

    fun selectExposureRows(): List<String>
}
