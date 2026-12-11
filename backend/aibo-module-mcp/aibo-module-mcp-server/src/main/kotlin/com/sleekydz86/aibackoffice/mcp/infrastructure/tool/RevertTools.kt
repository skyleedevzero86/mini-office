package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecord
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecordStore
import com.sleekydz86.aibackoffice.mcp.application.tool.RevertibleTool
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolOutput
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolSchemas
import com.sleekydz86.aibackoffice.mcp.domain.ToolAccess
import java.time.Clock
import java.time.LocalDateTime
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component

@Component
class RevertChangeTool(
    private val records: ChangeRecordStore,
    tools: List<RevertibleTool>,
    private val clock: Clock = Zones.SEOUL_CLOCK,
) : BaseTool(
    "revert_change",
    "승인한 변경 되돌리기",
    "툴로 바꾼 편성 게시, 작품 숨김, 외부 ID 연결, 현지화, TMDB 반영을 바꾸기 전 값으로 되돌린다. 승인을 거친 뒤에만 실행되고, 그 사이 다른 작업이 값을 또 바꿨으면 되돌리지 않는다.",
    ToolSchemas.obj(
        CHANGE_ID to ToolSchemas.integer("되돌릴 변경 기록 번호. 실행 결과의 changeId 값", 1),
        ToolSchemas.reason(),
        required = listOf(CHANGE_ID, "reason"),
    ),
) {

    @Autowired
    constructor(records: ChangeRecordStore, provider: ObjectProvider<RevertibleTool>) :
        this(records, provider.orderedStream().toList())

    private val byName: Map<String, RevertibleTool> = tools.associateBy { it.definition.name }

    override fun scopeChannel(call: ToolCall): String? = call.arguments.long(CHANGE_ID)?.let(records::find)?.scopeChannel

    override fun precheck(call: ToolCall) {
        call.arguments.requireText("reason", MAX_REASON)
        val record = record(call)
        tool(record).verifyUnchanged(call, record)
    }

    override fun execute(call: ToolCall): ToolOutput {
        val approvalId = call.approvalId
            ?: throw BusinessException(ErrorCode.APPROVAL_REQUIRED, "되돌리기는 승인을 거친 실행으로만 할 수 있습니다.")
        val record = record(call)
        val tool = tool(record)
        tool.verifyUnchanged(call, record)
        val output = tool.revert(call, record)
        if (!records.markReverted(record.requireId(), approvalId, LocalDateTime.now(clock))) {
            throw BusinessException(ErrorCode.INVALID_STATE, "이미 되돌린 변경입니다.")
        }
        return ToolOutput(
            data = mapOf(
                CHANGE_ID to record.id,
                "originalApprovalId" to record.approvalId,
                "toolName" to record.toolName,
                "targetType" to record.targetType,
                "targetId" to record.targetId,
                "result" to output.data,
            ),
            message = "변경 기록 ${record.id}번을 되돌렸습니다. 처음 바꾼 승인 번호는 ${record.approvalId ?: "없음"} 입니다.",
        )
    }

    private fun record(call: ToolCall): ChangeRecord {
        val record = records.find(call.arguments.requireLong(CHANGE_ID))
            ?: throw BusinessException(ErrorCode.NOT_FOUND, "되돌릴 변경 기록을 찾을 수 없습니다.")
        if (record.reverted) {
            throw BusinessException(ErrorCode.INVALID_STATE, "이미 되돌린 변경입니다. 되돌린 승인 번호는 ${record.revertedByApprovalId} 입니다.")
        }
        if (!ToolAccess.permitted(call.user, record.requiredPermission)) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "이 변경을 되돌리려면 ${record.requiredPermission} 권한이 필요합니다.")
        }
        return record
    }

    private fun tool(record: ChangeRecord): RevertibleTool =
        byName[record.toolName] ?: throw BusinessException(ErrorCode.INVALID_STATE, "되돌릴 수 없는 툴로 바꾼 변경입니다: ${record.toolName}")

    companion object {
        const val CHANGE_ID = "changeId"
        private const val MAX_REASON = 2000
    }
}
