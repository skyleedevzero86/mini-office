package com.sleekydz86.aibackoffice.framework.web.config

import java.time.Duration
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("aibo.alert")
data class AiboAlertProperties(
    val enabled: Boolean = false,
    val discordWebhookUrl: String = "",
    val username: String = "aibo 서비스 알림",
    val quietPeriod: Duration = Duration.ofMinutes(5),
    val queueCapacity: Int = 100,
    val timeout: Duration = Duration.ofSeconds(5),
) {
    val active: Boolean get() = enabled && discordWebhookUrl.isNotBlank()
}
