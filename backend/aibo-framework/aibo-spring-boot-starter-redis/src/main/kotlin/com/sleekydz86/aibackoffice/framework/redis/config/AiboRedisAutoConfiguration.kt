package com.sleekydz86.aibackoffice.framework.redis.config

import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.framework.redis.core.RedisRateLimiter
import com.sleekydz86.aibackoffice.framework.redis.core.RedisTokenRevocationChecker
import io.lettuce.core.ClientOptions
import io.lettuce.core.SocketOptions
import java.time.Duration
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.data.redis.core.StringRedisTemplate

@AutoConfiguration
class AiboRedisAutoConfiguration {

    @Bean
    fun aiboLettuceTimeouts(): LettuceClientConfigurationBuilderCustomizer = LettuceClientConfigurationBuilderCustomizer { builder ->
        builder.commandTimeout(COMMAND_TIMEOUT)
        builder.clientOptions(
            ClientOptions.builder()
                .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
                .socketOptions(SocketOptions.builder().connectTimeout(COMMAND_TIMEOUT).build())
                .build(),
        )
    }

    @Bean
    fun redisTokenRevocationChecker(redis: ObjectProvider<StringRedisTemplate>): RedisTokenRevocationChecker =
        RedisTokenRevocationChecker(redis)

    @Bean
    fun redisRateLimiter(redis: ObjectProvider<StringRedisTemplate>, alerts: ObjectProvider<ServiceAlerts>): RedisRateLimiter =
        RedisRateLimiter(redis, alerts = alerts.getIfAvailable { ServiceAlerts.NONE })

    companion object {
        private val COMMAND_TIMEOUT: Duration = Duration.ofMillis(500)
    }
}
