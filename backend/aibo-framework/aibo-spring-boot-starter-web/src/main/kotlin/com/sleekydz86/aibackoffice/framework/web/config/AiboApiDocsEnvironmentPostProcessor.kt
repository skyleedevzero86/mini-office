package com.sleekydz86.aibackoffice.framework.web.config

import com.sleekydz86.aibackoffice.common.ApiDocs
import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.Ordered
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

class AiboApiDocsEnvironmentPostProcessor : EnvironmentPostProcessor, Ordered {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        environment.propertySources.addLast(
            MapPropertySource(DEFAULTS_SOURCE, mapOf("springdoc.paths-to-exclude" to "${ApiDocs.INTERNAL_PATH_PREFIX}/**")),
        )
        if (!environment.getProperty(ApiDocs.ENABLED_PROPERTY, Boolean::class.java, true)) {
            environment.propertySources.addFirst(
                MapPropertySource(
                    SWITCH_SOURCE,
                    mapOf("springdoc.api-docs.enabled" to "false", "springdoc.swagger-ui.enabled" to "false"),
                ),
            )
        }
    }

    override fun getOrder(): Int = Ordered.LOWEST_PRECEDENCE

    companion object {
        const val DEFAULTS_SOURCE = "aiboApiDocsDefaults"
        const val SWITCH_SOURCE = "aiboApiDocsSwitch"
    }
}
