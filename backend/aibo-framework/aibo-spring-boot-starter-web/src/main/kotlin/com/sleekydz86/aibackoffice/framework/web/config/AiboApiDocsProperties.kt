package com.sleekydz86.aibackoffice.framework.web.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("aibo.api-docs")
data class AiboApiDocsProperties(
    val enabled: Boolean = true,
    val title: String = "",
    val description: String = "",
)
