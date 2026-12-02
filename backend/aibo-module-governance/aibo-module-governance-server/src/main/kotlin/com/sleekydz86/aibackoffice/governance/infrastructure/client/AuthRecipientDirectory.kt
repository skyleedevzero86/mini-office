package com.sleekydz86.aibackoffice.governance.infrastructure.client

import com.sleekydz86.aibackoffice.auth.api.UserAuthorityResponse
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.audit.core.ServiceTokenProvider
import com.sleekydz86.aibackoffice.governance.application.RecipientDirectory
import com.sleekydz86.aibackoffice.governance.infrastructure.config.GovernanceProperties
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException

@Component
class AuthRecipientDirectory(
    downstreamRestClient: RestClient,
    properties: GovernanceProperties,
    private val tokens: ServiceTokenProvider,
) : RecipientDirectory {

    private val log = LoggerFactory.getLogger(javaClass)
    private val client = downstreamRestClient.mutate().baseUrl(properties.authUrl.trimEnd('/')).build()

    override fun requireActive(userId: String) {
        val authority = try {
            client.get()
                .uri("/internal/auth/users/{userId}/authority", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${tokens.token()}")
                .retrieve()
                .body(UserAuthorityResponse::class.java)
        } catch (error: HttpClientErrorException.NotFound) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "받는 사람을 찾을 수 없습니다.")
        } catch (error: RestClientException) {
            log.warn("받는 사람을 auth에 확인하지 못했습니다. 받는 사람={} 이유={}", userId, error.message)
            throw BusinessException(ErrorCode.UPSTREAM_FAILED, "받는 사람을 확인하지 못했습니다. 잠시 뒤 다시 보내 주세요.")
        }
        if (authority == null || !authority.active) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "받는 사람이 아직 승인되지 않았거나 정지 또는 탈퇴한 계정이라 메시지를 보낼 수 없습니다.")
        }
    }
}
