package com.sleekydz86.aibackoffice.framework.audit.config

import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxMapper
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxRelay
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxStore
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.framework.audit.core.AuditSink
import com.sleekydz86.aibackoffice.framework.audit.core.HttpAuditSink
import com.sleekydz86.aibackoffice.framework.audit.core.ServiceTokenProvider
import java.net.http.HttpClient
import java.time.Duration
import org.mybatis.spring.SqlSessionTemplate
import org.mybatis.spring.boot.autoconfigure.ConfigurationCustomizer
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper

@AutoConfiguration(after = [MybatisAutoConfiguration::class])
@EnableScheduling
@EnableConfigurationProperties(AiboAuditProperties::class)
class AiboAuditAutoConfiguration {

    @Bean
    fun auditOutboxMapperRegistration(): ConfigurationCustomizer =
        ConfigurationCustomizer { configuration ->
            if (!configuration.hasMapper(AuditOutboxMapper::class.java)) {
                configuration.addMapper(AuditOutboxMapper::class.java)
            }
        }

    @Bean
    @ConditionalOnBean(SqlSessionTemplate::class)
    fun auditOutboxStore(sessions: SqlSessionTemplate, transactionManager: PlatformTransactionManager): AuditOutboxStore =
        AuditOutboxStore(sessions.getMapper(AuditOutboxMapper::class.java), TransactionTemplate(transactionManager))

    @Bean
    @ConditionalOnBean(AuditOutboxStore::class)
    fun auditRecorder(
        store: AuditOutboxStore,
        jsonMapper: JsonMapper,
        @Value("\${spring.application.name:aibo}") serviceName: String,
    ): AuditRecorder = AuditRecorder(store, jsonMapper, serviceName.removePrefix("aibo-"))

    @Bean
    @ConditionalOnMissingBean
    fun serviceTokenProvider(builder: RestClient.Builder, properties: AiboAuditProperties): ServiceTokenProvider =
        ServiceTokenProvider(builder.build(), properties)

    @Bean
    @ConditionalOnMissingBean
    fun auditSink(builder: RestClient.Builder, properties: AiboAuditProperties, tokens: ServiceTokenProvider): AuditSink {
        val httpClient = HttpClient.newBuilder().connectTimeout(SEND_CONNECT_TIMEOUT).build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply { setReadTimeout(SEND_READ_TIMEOUT) }
        return HttpAuditSink(builder.requestFactory(requestFactory).build(), properties, tokens)
    }

    @Bean
    @ConditionalOnBean(AuditOutboxStore::class)
    fun auditOutboxRelay(
        store: AuditOutboxStore,
        sink: AuditSink,
        properties: AiboAuditProperties,
        alerts: ObjectProvider<ServiceAlerts>,
    ): AuditOutboxRelay = AuditOutboxRelay(store, sink, properties, alerts.getIfAvailable { ServiceAlerts.NONE })

    companion object {
        private val SEND_CONNECT_TIMEOUT: Duration = Duration.ofSeconds(3)
        private val SEND_READ_TIMEOUT: Duration = Duration.ofSeconds(10)
    }
}
