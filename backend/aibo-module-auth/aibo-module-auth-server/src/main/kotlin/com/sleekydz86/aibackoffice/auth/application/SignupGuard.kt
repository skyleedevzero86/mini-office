package com.sleekydz86.aibackoffice.auth.application

import com.sleekydz86.aibackoffice.auth.infrastructure.config.AuthProperties
import com.sleekydz86.aibackoffice.framework.redis.core.RedisRateLimiter
import org.springframework.stereotype.Component

@Component
class SignupGuard(
    private val rateLimiter: RedisRateLimiter,
    private val properties: AuthProperties,
) {

    fun requireAllowed(clientAddress: String) {
        rateLimiter.acquireOrThrow(RATE_NAME, clientAddress.ifBlank { UNKNOWN }, properties.signupRateLimit, properties.signupRateWindow)
    }

    companion object {
        const val RATE_NAME = "auth.signup"
        private const val UNKNOWN = "unknown"

        fun clientAddress(forwardedFor: String?, remoteAddress: String?): String =
            forwardedFor?.split(',')?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }?.take(64)
                ?: remoteAddress?.take(64).orEmpty()
    }
}
