package com.sleekydz86.aibackoffice.mcp.infrastructure.client

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.governance.api.ApprovalExecuteRequest
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.governance.api.GovernanceInternalApi
import com.sleekydz86.aibackoffice.mcp.application.ApprovalMatch
import com.sleekydz86.aibackoffice.mcp.application.ApprovalRecheck
import com.sleekydz86.aibackoffice.mcp.infrastructure.config.McpConfiguration
import com.sleekydz86.aibackoffice.mcp.infrastructure.config.McpProperties
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import tools.jackson.databind.json.JsonMapper

@Component
class GovernanceApprovalRecheck(
    private val downstreamRestClient: RestClient,
    private val properties: McpProperties,
    private val jsonMapper: JsonMapper,
) : ApprovalRecheck {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun check(user: LoginUser, approvalId: Long, request: ApprovalExecuteRequest) {
        if (properties.governanceUrl.isBlank()) {
            throw BusinessException(ErrorCode.SERVICE_NOT_CONFIGURED, "승인을 다시 확인할 governance 주소가 비어 있습니다.")
        }
        val approval = fetch(user, approvalId)
        ApprovalMatch.mismatch(approval, user, request, jsonMapper)?.let { reason ->
            log.warn("governance에 다시 확인한 승인과 맞지 않아 실행하지 않습니다. 승인 요청={} 툴={} 이유={}", approvalId, request.toolName, reason)
            throw BusinessException(ErrorCode.APPROVAL_REQUIRED, reason)
        }
    }

    private fun fetch(user: LoginUser, approvalId: Long): ApprovalResponse {
        val client = downstreamRestClient.mutate()
            .baseUrl(properties.governanceUrl.trimEnd('/'))
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer ${user.rawToken}")
            .build()
        return try {
            McpConfiguration.proxy(client, GovernanceInternalApi::class.java).approval(approvalId)
        } catch (error: HttpClientErrorException.NotFound) {
            throw BusinessException(ErrorCode.APPROVAL_REQUIRED, "승인 요청 ${approvalId}번을 찾을 수 없습니다.")
        } catch (error: RestClientException) {
            log.warn("governance에 승인 상태를 확인하지 못해 실행하지 않습니다. 승인 요청={} 이유={}", approvalId, error.message)
            throw BusinessException(ErrorCode.UPSTREAM_FAILED, "승인 상태를 확인하지 못해 실행하지 않았습니다. 잠시 뒤 다시 시도하세요.")
        }
    }
}
