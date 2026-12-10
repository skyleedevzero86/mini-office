package com.sleekydz86.aibackoffice.operation.infrastructure.client

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.audit.config.AiboAuditProperties
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.operation.application.ApprovalExpectation
import com.sleekydz86.aibackoffice.operation.application.ApprovalVerifier
import java.net.http.HttpClient
import java.time.Duration
import org.slf4j.LoggerFactory
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException

@Component
class GovernanceApprovalVerifier(
    private val properties: AiboAuditProperties,
    builder: RestClient.Builder,
) : ApprovalVerifier {

    private val log = LoggerFactory.getLogger(javaClass)

    private val client: RestClient = builder.clone()
        .requestFactory(
            JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build())
                .apply { setReadTimeout(Duration.ofSeconds(10)) },
        )
        .build()

    override fun verify(user: LoginUser, approvalId: Long, expectation: ApprovalExpectation) {
        if (properties.governanceUrl.isBlank()) {
            throw BusinessException(ErrorCode.SERVICE_NOT_CONFIGURED, "승인을 확인할 governance 주소 aibo.audit.governance-url 이 비어 있습니다.")
        }
        val approval = fetch(user, approvalId)
        if (approval.status != APPROVED) {
            throw denied("승인 요청 ${approvalId}번은 지금 ${approval.status} 상태라 실행할 수 없습니다.")
        }
        if (user.onBehalfOf != null && approval.requesterId != user.onBehalfOf) {
            throw denied("승인 요청 ${approvalId}번의 요청자와 실행을 맡긴 사용자가 다릅니다.")
        }
        if (approval.toolName !in expectation.tools) {
            throw denied("승인 요청 ${approvalId}번은 ${approval.toolName} 승인이라 이 작업에 쓸 수 없습니다.")
        }
        val name = expectation.targetName ?: return
        if (approval.toolName !in expectation.targetTools) return
        val approved = approval.arguments[name]?.toString()?.toLongOrNull()
            ?: throw denied("승인 요청 ${approvalId}번에 대상 번호 $name 이 없어 이 작업에 쓸 수 없습니다.")
        if (approved != expectation.targetId) {
            throw denied("승인 요청 ${approvalId}번은 $name ${approved} 에 대한 승인이라 ${expectation.targetId} 에 쓸 수 없습니다.")
        }
    }

    private fun fetch(user: LoginUser, approvalId: Long): ApprovalResponse = try {
        client.get()
            .uri(properties.governanceUrl.trimEnd('/') + "/internal/governance/approvals/{approvalId}", approvalId)
            .headers { it.setBearerAuth(user.rawToken) }
            .retrieve()
            .body(ApprovalResponse::class.java)
            ?: throw denied("승인 요청 ${approvalId}번의 응답이 비어 있습니다.")
    } catch (error: HttpClientErrorException.NotFound) {
        throw denied("승인 요청 ${approvalId}번을 찾을 수 없습니다.")
    } catch (error: RestClientException) {
        log.warn("governance에 승인 상태를 확인하지 못해 실행하지 않습니다. 승인 요청={} 이유={}", approvalId, error.message)
        throw BusinessException(ErrorCode.UPSTREAM_FAILED, "승인 상태를 확인하지 못했습니다. 잠시 뒤 다시 시도하세요.")
    }

    private fun denied(message: String) = BusinessException(ErrorCode.APPROVAL_REQUIRED, message)

    companion object {
        private const val APPROVED = "APPROVED"
    }
}
