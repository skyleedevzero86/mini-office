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
        defaults["springdoc.swagger-ui.urls[0].name"] = ApiDocsServices.ALL_NAME
        defaults["springdoc.swagger-ui.urls[0].display-name"] = "1. ${ApiDocsServices.ALL_DISPLAY_NAME}"
        defaults["springdoc.swagger-ui.urls[0].url"] = ApiDocsServices.ALL_DOCS_PATH
        ApiDocsServices.ALL.forEachIndexed { index, service ->
            defaults["springdoc.swagger-ui.urls[${index + 1}].name"] = service.name
            defaults["springdoc.swagger-ui.urls[${index + 1}].display-name"] = "${index + 2}. ${service.displayName}"
            defaults["springdoc.swagger-ui.urls[${index + 1}].url"] = service.gatewayDocsPath
        }
        defaults["springdoc.swagger-ui.urls-primary-name"] = ApiDocsServices.ALL_NAME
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
