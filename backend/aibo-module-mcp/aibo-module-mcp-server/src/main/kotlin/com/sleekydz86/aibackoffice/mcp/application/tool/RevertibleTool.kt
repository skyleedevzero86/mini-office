package com.sleekydz86.aibackoffice.mcp.application.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecord

data class ChangeSnapshot(
    val targetType: String,
    val targetId: String,
    val value: Map<String, Any?>,
)

interface RevertibleTool : McpToolHandler {

    fun snapshot(call: ToolCall): ChangeSnapshot?

    fun verifyUnchanged(call: ToolCall, record: ChangeRecord)

    fun revert(call: ToolCall, record: ChangeRecord): ToolOutput
}

object ChangeValues {

    const val PRESENT = "present"

    fun same(left: Map<String, Any?>?, right: Map<String, Any?>?): Boolean = normalize(left) == normalize(right)

    fun requireSame(current: Map<String, Any?>, record: ChangeRecord) {
        if (!same(current, record.afterValue)) {
            throw BusinessException(
                ErrorCode.CONFLICT,
                "바꾼 뒤에 다른 작업이 값을 또 바꿔서 되돌리지 않았습니다. 지금 값을 확인한 뒤 다시 요청하세요.",
            )
        }
    }

    fun long(value: Map<String, Any?>, key: String): Long = when (val found = value[key]) {
        is Number -> found.toLong()
        else -> found?.toString()?.toLongOrNull()
            ?: throw BusinessException(ErrorCode.INVALID_STATE, "변경 기록에 $key 값이 없어 되돌릴 수 없습니다.")
    }

    fun string(value: Map<String, Any?>, key: String): String =
        value[key]?.toString() ?: throw BusinessException(ErrorCode.INVALID_STATE, "변경 기록에 $key 값이 없어 되돌릴 수 없습니다.")

    fun present(value: Map<String, Any?>?): Boolean = value?.get(PRESENT) == true

    fun rows(source: Map<String, Any?>, key: String): List<Map<String, Any?>> =
        (source[key] as? List<*>).orEmpty().mapNotNull { row ->
            (row as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }
        }

    private fun normalize(value: Map<String, Any?>?): Map<String, String?>? = value?.mapValues { it.value?.toString() }
}
