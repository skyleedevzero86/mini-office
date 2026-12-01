package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.governance.domain.ActionCount
import com.sleekydz86.aibackoffice.governance.domain.AuditLog
import com.sleekydz86.aibackoffice.governance.domain.AuditLogFilter
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface AuditLogMapper {

    fun insertAll(@Param("logs") logs: List<AuditLog>): Int

    fun search(
        @Param("filter") filter: AuditLogFilter,
        @Param("ascending") ascending: Boolean,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<AuditLog>

    fun count(@Param("filter") filter: AuditLogFilter): Long

    fun humanActions(
        @Param("actorType") actorType: ActorType,
        @Param("result") result: AuditResult,
        @Param("since") since: LocalDateTime,
        @Param("limit") limit: Int,
    ): List<ActionCount>

    fun actionsByPrefix(
        @Param("actorType") actorType: ActorType,
        @Param("prefix") prefix: String,
        @Param("since") since: LocalDateTime,
        @Param("limit") limit: Int,
    ): List<ActionCount>
}
