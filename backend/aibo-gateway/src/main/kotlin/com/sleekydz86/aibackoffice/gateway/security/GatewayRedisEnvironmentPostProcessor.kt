package com.sleekydz86.aibackoffice.gateway.security

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.Ordered
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

class GatewayRedisEnvironmentPostProcessor : EnvironmentPostProcessor, Ordered {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        environment.propertySources.addLast(
            MapPropertySource(
                DEFAULTS_SOURCE,
                mapOf(
                    "spring.data.redis.host" to "\${REDIS_HOST:localhost}",
                    "spring.data.redis.port" to "\${REDIS_PORT:6379}",
                    "spring.data.redis.password" to "\${REDIS_PASSWORD:}",
                    "spring.data.redis.timeout" to "500ms",
                    "spring.data.redis.connect-timeout" to "500ms",
                ),
            ),
        )
    }

    override fun getOrder(): Int = Ordered.LOWEST_PRECEDENCE

    companion object {
        const val DEFAULTS_SOURCE = "aiboGatewayRedisDefaults"
    }
}
