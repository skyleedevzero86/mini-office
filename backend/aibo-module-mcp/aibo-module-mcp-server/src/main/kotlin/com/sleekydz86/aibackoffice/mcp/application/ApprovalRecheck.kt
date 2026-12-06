package com.sleekydz86.aibackoffice.mcp.application

import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.governance.api.ApprovalExecuteRequest
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import java.util.TreeMap
import tools.jackson.databind.json.JsonMapper

fun interface ApprovalRecheck {
    fun check(user: LoginUser, approvalId: Long, request: ApprovalExecuteRequest)
}

object ApprovalMatch {

    private const val APPROVED = "APPROVED"

    fun mismatch(approval: ApprovalResponse, user: LoginUser, request: ApprovalExecuteRequest, jsonMapper: JsonMapper): String? {
        if (approval.status != APPROVED) {
            return "승인 요청 ${approval.id}번은 지금 ${approval.status} 상태라 실행할 수 없습니다."
        }
        if (approval.requesterId != user.onBehalfOf) {
            return "승인 요청 ${approval.id}번의 요청자와 실행을 맡긴 사용자가 다릅니다."
        }
        if (approval.toolName != request.toolName) {
            return "승인 요청 ${approval.id}번은 ${approval.toolName} 승인이라 ${request.toolName} 실행에 쓸 수 없습니다."
        }
        if (canonical(approval.arguments, jsonMapper) != canonical(request.arguments, jsonMapper)) {
            return "승인 요청 ${approval.id}번에서 승인한 인자와 실행하려는 인자가 다릅니다."
        }
        return null
    }

    private fun canonical(value: Map<String, Any?>, jsonMapper: JsonMapper): String = jsonMapper.writeValueAsString(sorted(value))

    private fun sorted(value: Any?): Any? = when (value) {
        is Map<*, *> -> TreeMap<String, Any?>().apply { value.forEach { (key, item) -> put(key.toString(), sorted(item)) } }
        is List<*> -> value.map(::sorted)
        else -> value
    }
}
