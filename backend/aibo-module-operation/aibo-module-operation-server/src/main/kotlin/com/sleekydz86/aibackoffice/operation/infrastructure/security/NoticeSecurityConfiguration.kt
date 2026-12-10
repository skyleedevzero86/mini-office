package com.sleekydz86.aibackoffice.operation.infrastructure.security

import com.sleekydz86.aibackoffice.framework.security.config.AuthorizeRequestsCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod

@Configuration(proxyBeanMethods = false)
class NoticeSecurityConfiguration {

    @Bean
    fun publicNoticeRequests(): AuthorizeRequestsCustomizer = AuthorizeRequestsCustomizer { registry ->
        registry.requestMatchers(HttpMethod.GET, PUBLIC_NOTICES, "$PUBLIC_NOTICES/*/attachments").permitAll()
    }

    companion object {
        const val PUBLIC_NOTICES = "/api/operation/notices/public"
    }
}
