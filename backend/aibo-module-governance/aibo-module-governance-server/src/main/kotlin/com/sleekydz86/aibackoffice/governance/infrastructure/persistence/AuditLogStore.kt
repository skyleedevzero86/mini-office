package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.governance.domain.ActionCount
import com.sleekydz86.aibackoffice.governance.domain.AuditLog
import com.sleekydz86.aibackoffice.governance.domain.AuditLogFilter
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class AuditLogStore(private val mapper: AuditLogMapper) {

    fun insertAll(logs: List<AuditLog>) {
        if (logs.isEmpty()) return
        mapper.insertAll(logs)
    }

    fun search(filter: AuditLogFilter, offset: Int, limit: Int, ascending: Boolean): List<AuditLog> =
        mapper.search(filter, ascending, offset, limit)

    fun count(filter: AuditLogFilter): Long = mapper.count(filter)

    fun humanActions(since: LocalDateTime, limit: Int): List<ActionCount> =
        mapper.humanActions(ActorType.HUMAN, AuditResult.SUCCESS, since, limit)

    fun consistencyActions(since: LocalDateTime, limit: Int): List<ActionCount> =
        mapper.actionsByPrefix(ActorType.SYSTEM, CONSISTENCY_PREFIX, since, limit)

    companion object {
        private const val CONSISTENCY_PREFIX = "consistency."
    }
}
