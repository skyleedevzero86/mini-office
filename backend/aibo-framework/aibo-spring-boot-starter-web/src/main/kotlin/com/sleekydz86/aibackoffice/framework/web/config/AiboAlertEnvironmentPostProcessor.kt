package com.sleekydz86.aibackoffice.framework.web.config

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.Ordered
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

class AiboAlertEnvironmentPostProcessor : EnvironmentPostProcessor, Ordered {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        environment.propertySources.addLast(
            MapPropertySource(DEFAULTS_SOURCE, mapOf("aibo.alert.discord-webhook-url" to "\${DISCORD_WEBHOOK_URL:}")),
        )
    }

    override fun getOrder(): Int = Ordered.LOWEST_PRECEDENCE

    companion object {
        const val DEFAULTS_SOURCE = "aiboAlertDefaults"
    }
}
