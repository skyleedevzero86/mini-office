package com.sleekydz86.aibackoffice.mcp.infrastructure.persistence

import com.sleekydz86.aibackoffice.mcp.application.ChangeRecord
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecordStore
import java.time.LocalDateTime
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

@Component
class MyBatisChangeRecordStore(
    private val mapper: ChangeRecordMapper,
    private val jsonMapper: JsonMapper,
) : ChangeRecordStore {

    override fun save(record: ChangeRecord): Long {
        val key = GeneratedKey()
        mapper.insert(
            ChangeRecordRow(
                id = null,
                approvalId = record.approvalId,
                toolName = record.toolName,
                targetType = record.targetType,
                targetId = record.targetId,
                scopeChannel = record.scopeChannel,
                requiredPermission = record.requiredPermission,
                beforeJson = record.beforeValue?.let(jsonMapper::writeValueAsString),
                afterJson = jsonMapper.writeValueAsString(record.afterValue),
                changedBy = record.changedBy,
                revertedByApprovalId = null,
                revertedAt = null,
                createdAt = null,
            ),
            key,
        )
        return key.id ?: throw IllegalStateException("변경 기록 번호를 받지 못했습니다.")
    }

    override fun find(id: Long): ChangeRecord? = mapper.selectById(id)?.let { row ->
        ChangeRecord(
            id = row.id,
            approvalId = row.approvalId,
            toolName = row.toolName,
            targetType = row.targetType,
            targetId = row.targetId,
            scopeChannel = row.scopeChannel,
            requiredPermission = row.requiredPermission,
            beforeValue = row.beforeJson?.let(::read),
            afterValue = read(row.afterJson),
            changedBy = row.changedBy,
            revertedByApprovalId = row.revertedByApprovalId,
            revertedAt = row.revertedAt,
            createdAt = row.createdAt,
        )
    }

    override fun markReverted(id: Long, revertApprovalId: Long, at: LocalDateTime): Boolean =
        mapper.markReverted(id, revertApprovalId, at) == 1

    private fun read(json: String): Map<String, Any?> =
        jsonMapper.readValue(json, Map::class.java).entries.associate { it.key.toString() to it.value }
}
