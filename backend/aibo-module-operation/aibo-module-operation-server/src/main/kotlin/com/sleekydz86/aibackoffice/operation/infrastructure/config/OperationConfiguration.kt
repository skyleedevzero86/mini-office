package com.sleekydz86.aibackoffice.operation.infrastructure.config

import com.sleekydz86.aibackoffice.common.Zones
import java.time.Clock
import java.time.Duration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@ConfigurationProperties("aibo.consistency")
data class ConsistencyProperties(
    val enabled: Boolean = true,
    val lockLease: Duration = Duration.ofMinutes(30),
)

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ConsistencyProperties::class)
class OperationConfiguration {

    @Bean
    @ConditionalOnMissingBean
    fun clock(): Clock = Zones.SEOUL_CLOCK
}
