package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sleekydz86.aibackoffice.common.ApiDocs

data class ApiDocsService(
    val name: String,
    val displayName: String,
    val urlVariable: String,
    val defaultUrl: String,
) {
    val gatewayDocsPath: String get() = "${ApiDocs.DOCS_PATH}/$name"

    val urlPlaceholder: String get() = "\${$urlVariable:$defaultUrl}"
}

object ApiDocsServices {
    val ALL: List<ApiDocsService> = listOf(
        ApiDocsService("auth", "aibo 인증 서비스", "AUTH_URL", "http://localhost:8081"),
        ApiDocsService("operation", "aibo 운영 서비스", "OPERATION_URL", "http://localhost:8082"),
        ApiDocsService("governance", "aibo 승인과 감사 서비스", "GOVERNANCE_URL", "http://localhost:8083"),
        ApiDocsService("agent", "aibo 에이전트 서비스", "AGENT_URL", "http://localhost:8084"),
        ApiDocsService("mcp", "aibo MCP 도구 서비스", "MCP_URL", "http://localhost:8085"),
    )
}
