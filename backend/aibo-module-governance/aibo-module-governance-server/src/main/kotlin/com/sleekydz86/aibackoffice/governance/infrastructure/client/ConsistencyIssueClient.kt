package com.sleekydz86.aibackoffice.governance.infrastructure.client

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.audit.core.ServiceTokenProvider
import com.sleekydz86.aibackoffice.governance.infrastructure.config.GovernanceProperties
import com.sleekydz86.aibackoffice.operation.api.IssueCreateRequest
import com.sleekydz86.aibackoffice.operation.api.OperationInternalApi
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

interface ConsistencyIssueReporter {
    fun report(request: IssueCreateRequest, idempotencyKey: String): Long
}

@Component
class OperationConsistencyIssueReporter(
    private val downstreamRestClient: RestClient,
    private val properties: GovernanceProperties,
    private val tokens: ServiceTokenProvider,
) : ConsistencyIssueReporter {

    private val operation: OperationInternalApi by lazy {
        val client = downstreamRestClient.mutate()
            .baseUrl(properties.operationUrl.trimEnd('/'))
            .requestInterceptor { request, body, execution ->
                request.headers.setBearerAuth(tokens.token())
                execution.execute(request, body)
            }
            .build()
        HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build().createClient(OperationInternalApi::class.java)
    }

    override fun report(request: IssueCreateRequest, idempotencyKey: String): Long {
        if (properties.operationUrl.isBlank()) {
            throw BusinessException(ErrorCode.SERVICE_NOT_CONFIGURED, "operation 주소 설정 aibo.governance.operation-url 이 비어 있습니다.")
        }
        val body = operation.createIssue(request, idempotencyKey)
        return (body["id"] as? Number)?.toLong()
            ?: throw BusinessException(ErrorCode.UPSTREAM_FAILED, "operation 이 만든 이슈 번호를 돌려주지 않았습니다.")
    }
}
