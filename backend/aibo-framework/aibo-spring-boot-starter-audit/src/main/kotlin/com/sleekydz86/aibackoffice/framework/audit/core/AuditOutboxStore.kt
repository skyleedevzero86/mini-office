package com.sleekydz86.aibackoffice.framework.audit.core

import java.time.Duration
import java.time.LocalDateTime
import org.springframework.transaction.support.TransactionTemplate

data class OutboxRow(val id: Long, val payload: String, val retryCount: Int)

open class AuditOutboxStore(
    private val mapper: AuditOutboxMapper,
    private val transactions: TransactionTemplate,
) {

    open fun insert(payload: String) {
        mapper.insert(payload, LocalDateTime.now())
    }

    open fun claim(batchSize: Int, lease: Duration): List<OutboxRow> = transactions.execute {
        val now = LocalDateTime.now()
        val rows = mapper.selectClaimable(now, batchSize)
        if (rows.isNotEmpty()) {
            mapper.extendLease(rows.map { it.id }, now.plus(lease))
        }
        rows
    } ?: emptyList()

    open fun markSent(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        mapper.markSent(ids)
    }

    open fun markRetry(row: OutboxRow, nextRetryAt: LocalDateTime, giveUp: Boolean) {
        mapper.markRetry(row.id, row.retryCount + 1, nextRetryAt, if (giveUp) "FAILED" else "PENDING")
    }
}
