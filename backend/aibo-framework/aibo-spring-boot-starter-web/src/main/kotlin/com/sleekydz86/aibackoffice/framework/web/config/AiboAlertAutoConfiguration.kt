package com.sleekydz86.aibackoffice.framework.web.config

import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.framework.web.core.alert.DiscordServiceAlerts
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean

@AutoConfiguration
@EnableConfigurationProperties(AiboAlertProperties::class)
class AiboAlertAutoConfiguration {

    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    @ConditionalOnMissingBean
    fun serviceAlerts(
        properties: AiboAlertProperties,
        @Value("\${spring.application.name:aibo}") applicationName: String,
    ): ServiceAlerts {
        if (!properties.active) {
            log.info("서비스 알림이 꺼져 있습니다. 켜려면 AIBO_ALERT_ENABLED 와 DISCORD_WEBHOOK_URL 을 넣으세요.")
            return ServiceAlerts.NONE
        }
        log.info("서비스 알림을 Discord로 보냅니다. 같은 알림은 {}분 안에 한 번만 보냅니다.", properties.quietPeriod.toMinutes())
        return DiscordServiceAlerts(properties, applicationName)
    }
}
