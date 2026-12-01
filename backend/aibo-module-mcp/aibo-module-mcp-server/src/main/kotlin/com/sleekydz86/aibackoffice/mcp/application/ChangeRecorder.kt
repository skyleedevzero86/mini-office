package com.sleekydz86.aibackoffice.mcp.application

import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeSnapshot
import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeValues
import com.sleekydz86.aibackoffice.mcp.application.tool.McpToolHandler
import com.sleekydz86.aibackoffice.mcp.application.tool.RevertibleTool
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class ChangeRecorder(private val records: ChangeRecordStore) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun capture(handler: McpToolHandler, call: ToolCall): ChangeSnapshot? {
        if (handler !is RevertibleTool) return null
        return try {
            handler.snapshot(call)
        } catch (error: Exception) {
            log.warn("바꾸기 전 값을 읽지 못해 되돌리기 기록을 남기지 않습니다. 툴={} 승인 요청={}", handler.definition.name, call.approvalId, error)
            null
        }
    }

    fun record(handler: McpToolHandler, call: ToolCall, before: ChangeSnapshot?, requiredPermission: String, scopeChannel: String?): Long? {
        if (before == null || handler !is RevertibleTool) return null
        val toolName = handler.definition.name
        return try {
            val after = handler.snapshot(call) ?: return null
            if (ChangeValues.same(before.value, after.value)) {
                log.info("바뀐 값이 없어 되돌리기 기록을 남기지 않습니다. 툴={} 대상={}", toolName, after.targetId)
                return null
            }
            val id = records.save(
                ChangeRecord(
                    id = null,
                    approvalId = call.approvalId,
                    toolName = toolName,
                    targetType = after.targetType,
                    targetId = after.targetId,
                    scopeChannel = scopeChannel,
                    requiredPermission = requiredPermission,
                    beforeValue = before.value,
                    afterValue = after.value,
                    changedBy = call.user.effectiveUserId,
                ),
            )
            log.info("되돌리기에 쓸 변경 기록을 남겼습니다. 변경={} 툴={} 대상={} 승인 요청={}", id, toolName, after.targetId, call.approvalId)
            id
        } catch (error: Exception) {
            log.error("바꾸는 일은 끝났지만 되돌리기에 쓸 변경 기록을 남기지 못했습니다. 툴={} 승인 요청={}", toolName, call.approvalId, error)
            null
        }
    }
}
