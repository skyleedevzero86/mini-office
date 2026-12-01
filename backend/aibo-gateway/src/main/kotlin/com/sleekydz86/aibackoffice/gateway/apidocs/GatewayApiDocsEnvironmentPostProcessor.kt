package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sleekydz86.aibackoffice.common.ApiDocs
import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.Ordered
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

class GatewayApiDocsEnvironmentPostProcessor : EnvironmentPostProcessor, Ordered {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        val defaults = linkedMapOf<String, Any>()
        ApiDocsServices.ALL.forEachIndexed { index, service ->
            defaults["springdoc.swagger-ui.urls[$index].name"] = service.name
            defaults["springdoc.swagger-ui.urls[$index].display-name"] = service.displayName
            defaults["springdoc.swagger-ui.urls[$index].url"] = service.gatewayDocsPath
        }
        defaults["springdoc.swagger-ui.urls-primary-name"] = ApiDocsServices.ALL.first().name
        environment.propertySources.addLast(MapPropertySource(DEFAULTS_SOURCE, defaults))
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
        const val DEFAULTS_SOURCE = "aiboGatewayApiDocsDefaults"
        const val SWITCH_SOURCE = "aiboGatewayApiDocsSwitch"
    }
}
