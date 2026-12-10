package com.sleekydz86.aibackoffice.operation.infrastructure.client

import com.sleekydz86.aibackoffice.auth.api.UserAuthorityResponse
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.audit.config.AiboAuditProperties
import com.sleekydz86.aibackoffice.framework.audit.core.ServiceTokenProvider
import com.sleekydz86.aibackoffice.operation.application.AssigneeDirectory
import java.net.http.HttpClient
import java.time.Duration
import org.slf4j.LoggerFactory
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException

@Component
class AuthAssigneeDirectory(
    private val properties: AiboAuditProperties,
    private val tokens: ServiceTokenProvider,
    builder: RestClient.Builder,
) : AssigneeDirectory {

    private val log = LoggerFactory.getLogger(javaClass)

    private val client: RestClient = builder.clone()
        .requestFactory(
            JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build())
                .apply { setReadTimeout(Duration.ofSeconds(5)) },
        )
        .build()

    override fun requireAssignable(userId: Long) {
        if (properties.authUrl.isBlank()) {
            throw BusinessException(ErrorCode.SERVICE_NOT_CONFIGURED, "담당자를 확인할 auth 주소 aibo.audit.auth-url 이 비어 있습니다.")
        }
        val authority = try {
            client.get()
                .uri(properties.authUrl.trimEnd('/') + "/internal/auth/users/{userId}/authority", userId)
                .headers { it.setBearerAuth(tokens.token()) }
                .retrieve()
                .body(UserAuthorityResponse::class.java)
        } catch (error: HttpClientErrorException.NotFound) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "담당자 ${userId}번 계정을 찾을 수 없습니다.")
        } catch (error: RestClientException) {
            log.warn("담당자를 auth에 확인하지 못해 배정하지 않습니다. 담당자={} 이유={}", userId, error.message)
            throw BusinessException(ErrorCode.UPSTREAM_FAILED, "담당자를 확인하지 못했습니다. 잠시 뒤 다시 시도하세요.")
        }
        if (authority == null || !authority.active) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "담당자 ${userId}번은 승인 대기, 정지, 탈퇴 중인 계정이라 배정할 수 없습니다.")
        }
        if (Permissions.ISSUE_READ !in authority.perms) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "담당자 ${userId}번에게 이슈를 볼 권한이 없어 배정할 수 없습니다.")
        }
    }
}
