package com.sleekydz86.aibackoffice.framework.web.config

import com.sleekydz86.aibackoffice.common.ApiDocs
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import io.swagger.v3.oas.models.servers.Server
import org.springdoc.core.customizers.GlobalOpenApiCustomizer
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(OpenAPI::class)
@ConditionalOnProperty(name = [ApiDocs.ENABLED_PROPERTY], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(AiboApiDocsProperties::class)
class AiboApiDocsAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    fun aiboOpenApi(
        properties: AiboApiDocsProperties,
        @Value("\${spring.application.name:aibo}") applicationName: String,
    ): OpenAPI = OpenAPI()
        .info(
            Info()
                .title(properties.title.ifBlank { "$applicationName API" })
                .description(
                    properties.description.ifBlank {
                        "aibo 백오피스 $applicationName 서비스의 API 문서입니다. 로그인으로 받은 액세스 토큰을 Authorize 버튼에 넣으면 호출할 수 있습니다."
                    },
                )
                .version("v1"),
        )
        .servers(listOf(Server().url("/")))
        .components(
            Components().addSecuritySchemes(
                ApiDocs.SECURITY_SCHEME,
                SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"),
            ),
        )
        .addSecurityItem(SecurityRequirement().addList(ApiDocs.SECURITY_SCHEME))

    @Bean
    fun aiboInternalPathsHidingCustomizer(): GlobalOpenApiCustomizer = GlobalOpenApiCustomizer { openApi ->
        openApi.paths?.keys?.removeIf(ApiDocs::isInternalPath)
        val usedTags = openApi.paths?.values.orEmpty()
            .flatMap { it.readOperations() }
            .flatMap { it.tags.orEmpty() }
            .toSet()
        openApi.tags?.removeIf { it.name !in usedTags }
    }
}
