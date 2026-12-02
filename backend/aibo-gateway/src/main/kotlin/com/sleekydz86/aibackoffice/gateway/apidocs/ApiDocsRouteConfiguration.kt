package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sleekydz86.aibackoffice.common.ApiDocs
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.cloud.gateway.route.RouteLocator
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.reactive.function.server.RouterFunction
import org.springframework.web.reactive.function.server.ServerResponse
import org.springframework.web.reactive.function.server.router

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = [ApiDocs.ENABLED_PROPERTY], havingValue = "true", matchIfMissing = true)
class ApiDocsRouteConfiguration {

    @Bean
    fun apiDocsAggregator(environment: Environment): ApiDocsAggregator = ApiDocsAggregator(environment)

    @Bean
    fun apiDocsRoutes(builder: RouteLocatorBuilder, environment: Environment): RouteLocator {
        val routes = builder.routes()
        ApiDocsServices.ALL.filterNot { it.rewritesPaths }.forEach { service ->
            val uri = environment.resolvePlaceholders(service.urlPlaceholder)
            routes.route("api-docs-${service.name}") { spec ->
                spec.path(service.gatewayDocsPath)
                    .filters { it.setPath(ApiDocs.DOCS_PATH).removeRequestHeader("Authorization") }
                    .uri(uri)
            }
        }
        return routes.build()
    }

    @Bean
    fun apiDocsHandlers(aggregator: ApiDocsAggregator): RouterFunction<ServerResponse> = router {
        GET(ApiDocsServices.ALL_DOCS_PATH) {
            aggregator.mergedDocs().flatMap { docs ->
                ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).bodyValue(docs)
            }
        }
        ApiDocsServices.ALL.filter { it.rewritesPaths }.forEach { service ->
            GET(service.gatewayDocsPath) {
                aggregator.serviceDocs(service)
                    .flatMap { docs -> ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).bodyValue(docs) }
                    .onErrorResume { ServerResponse.status(HttpStatus.BAD_GATEWAY).build() }
            }
        }
    }
}
