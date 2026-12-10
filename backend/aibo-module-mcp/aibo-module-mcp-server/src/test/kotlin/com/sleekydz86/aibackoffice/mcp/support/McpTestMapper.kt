package com.sleekydz86.aibackoffice.mcp.support

import org.apache.ibatis.annotations.Mapper

@Mapper
interface McpTestMapper {

    fun deleteAuditOutbox(): Int

    fun deleteChangeRecords(): Int

    fun selectAuditPayloads(): List<String>

    fun countChangeRecords(): Int

    fun selectChangeRecord(): Map<String, Any?>?

    fun selectChangeRecordId(): Long?
}
