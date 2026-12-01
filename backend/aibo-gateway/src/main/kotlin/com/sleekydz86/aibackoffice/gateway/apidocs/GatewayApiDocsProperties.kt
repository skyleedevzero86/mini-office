package com.sleekydz86.aibackoffice.gateway.apidocs

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("aibo.api-docs")
data class GatewayApiDocsProperties(
    val enabled: Boolean = true,
)
