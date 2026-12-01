package com.sleekydz86.aibackoffice.framework.audit.core

import java.time.LocalDateTime
import org.apache.ibatis.annotations.Param

interface AuditOutboxMapper {

    fun insert(@Param("payload") payload: String, @Param("now") now: LocalDateTime): Int

    fun selectClaimable(@Param("now") now: LocalDateTime, @Param("limit") limit: Int): List<OutboxRow>

    fun extendLease(@Param("ids") ids: Collection<Long>, @Param("leaseUntil") leaseUntil: LocalDateTime): Int

    fun markSent(@Param("ids") ids: Collection<Long>): Int

    fun markRetry(
        @Param("id") id: Long,
        @Param("retryCount") retryCount: Int,
        @Param("nextRetryAt") nextRetryAt: LocalDateTime,
        @Param("status") status: String,
    ): Int
}
