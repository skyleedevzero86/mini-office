package com.sleekydz86.aibackoffice.auth.application

import com.sleekydz86.aibackoffice.auth.infrastructure.config.AuthProperties
import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.redis.core.RedisKeys
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component

@Component
class LoginAttemptGuard(
    private val redis: StringRedisTemplate,
    private val properties: AuthProperties,
    private val alerts: ServiceAlerts = ServiceAlerts.NONE,
) {

    fun requireNotLocked(email: String) {
        val failures = redis.opsForValue().get(RedisKeys.loginFailure(email))?.toIntOrNull() ?: 0
        if (failures >= properties.loginFailureLimit) {
            throw BusinessException(ErrorCode.ACCOUNT_LOCKED)
        }
    }

    fun recordFailure(email: String) {
        val key = RedisKeys.loginFailure(email)
        val count = redis.opsForValue().increment(key) ?: 1L
        if (count == 1L) redis.expire(key, properties.loginLockDuration)
        if (count == properties.loginFailureLimit.toLong()) {
            alerts.send(
                ServiceAlert(
                    key = "auth.lock:$email",
                    level = AlertLevel.WARN,
                    title = "로그인을 잠갔습니다",
                    lines = listOf(
                        "계정: ${ServiceAlerts.maskEmail(email)}",
                        "비밀번호를 ${properties.loginFailureLimit}번 틀려 ${properties.loginLockDuration.toMinutes()}분 동안 로그인을 막습니다.",
                        "본인이 아니라면 비밀번호를 노리는 시도일 수 있습니다.",
                    ),
                ),
            )
        }
    }

    fun clear(email: String) {
        redis.delete(RedisKeys.loginFailure(email))
    }
}
