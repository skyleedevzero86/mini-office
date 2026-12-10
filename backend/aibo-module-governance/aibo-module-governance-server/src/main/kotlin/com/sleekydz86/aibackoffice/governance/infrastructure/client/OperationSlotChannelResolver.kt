package com.sleekydz86.aibackoffice.governance.infrastructure.client

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.governance.application.SlotChannelResolver
import com.sleekydz86.aibackoffice.governance.infrastructure.config.GovernanceProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException

@Component
class OperationSlotChannelResolver(
    downstreamRestClient: RestClient,
    private val properties: GovernanceProperties,
) : SlotChannelResolver {

    private val log = LoggerFactory.getLogger(javaClass)
    private val client = downstreamRestClient.mutate().baseUrl(properties.operationUrl.trimEnd('/')).build()

    override fun channelOf(user: LoginUser, slotId: Long): String? {
        if (properties.operationUrl.isBlank()) {
            throw BusinessException(ErrorCode.SERVICE_NOT_CONFIGURED, "operation 주소 설정 aibo.governance.operation-url 이 비어 있어 편성 채널을 확인할 수 없습니다.")
        }
        val slot = try {
            client.get()
                .uri("/api/operation/schedule-slots/{slotId}", slotId)
                .headers { it.setBearerAuth(user.rawToken) }
                .retrieve()
                .body(Map::class.java)
        } catch (error: HttpClientErrorException.NotFound) {
            throw BusinessException(ErrorCode.NOT_FOUND, "편성 ${slotId}번을 찾을 수 없습니다.")
        } catch (error: HttpClientErrorException.Forbidden) {
            throw BusinessException(ErrorCode.SCOPE_DENIED, "편성 ${slotId}번을 볼 권한이 없습니다.")
        } catch (error: RestClientException) {
            log.warn("편성 채널을 operation에 확인하지 못했습니다. 편성={} 이유={}", slotId, error.message)
            throw BusinessException(ErrorCode.UPSTREAM_FAILED, "편성 채널을 확인하지 못했습니다. 잠시 뒤 다시 요청해 주세요.")
        }
        return (slot?.get("channelCode") as? String)?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    }
}
