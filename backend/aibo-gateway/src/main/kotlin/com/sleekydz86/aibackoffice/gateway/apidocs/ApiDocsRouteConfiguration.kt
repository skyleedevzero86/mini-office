package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sleekydz86.aibackoffice.common.ApiDocs
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.cloud.gateway.route.RouteLocator
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = [ApiDocs.ENABLED_PROPERTY], havingValue = "true", matchIfMissing = true)
class ApiDocsRouteConfiguration {

    @Bean
    fun apiDocsRoutes(builder: RouteLocatorBuilder, environment: Environment): RouteLocator {
        val routes = builder.routes()
        ApiDocsServices.ALL.forEach { service ->
            val uri = environment.resolvePlaceholders(service.urlPlaceholder)
            routes.route("api-docs-${service.name}") { spec ->
                spec.path(service.gatewayDocsPath)
                    .filters { it.setPath(ApiDocs.DOCS_PATH).removeRequestHeader("Authorization") }
                    .uri(uri)
            }
        }
        return routes.build()
    }
}
