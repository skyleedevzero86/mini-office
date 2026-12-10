package com.sleekydz86.aibackoffice.agent.infrastructure.budget

import com.sleekydz86.aibackoffice.agent.application.TokenBudget
import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.common.Zones
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate

class RedisTokenBudget(
    private val redis: ObjectProvider<StringRedisTemplate>,
    private val dailyLimit: Long,
    private val modelName: String,
    private val alerts: ServiceAlerts = ServiceAlerts.NONE,
    private val clock: Clock = Clock.system(Zones.SEOUL),
) : TokenBudget {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun requireRemaining() {
        if (dailyLimit <= 0) return
        val used = try {
            redis.getObject().opsForValue().get(key())?.toLongOrNull() ?: 0L
        } catch (error: DataAccessException) {
            log.warn("오늘 쓴 AI 토큰 수를 읽지 못해 이번 요청은 한도 검사 없이 보냅니다. 이유={}", error.message)
            return
        }
        if (used >= dailyLimit) {
            alerts.send(exhausted(used))
            throw BusinessException(ErrorCode.TOO_MANY_REQUESTS, "오늘 쓸 수 있는 AI 토큰을 모두 써서 내일 다시 쓸 수 있습니다.")
        }
    }

    override fun record(tokens: Long) {
        if (dailyLimit <= 0 || tokens <= 0) return
        try {
            val operations = redis.getObject().opsForValue()
            val key = key()
            val total = operations.increment(key, tokens) ?: tokens
            if (total == tokens) redis.getObject().expire(key, KEEP)
            if (total >= dailyLimit && total - tokens < dailyLimit) alerts.send(exhausted(total))
        } catch (error: DataAccessException) {
            log.warn("AI 토큰 사용량을 기록하지 못했습니다. 토큰={} 이유={}", tokens, error.message)
        }
    }

    private fun exhausted(used: Long) = ServiceAlert(
        key = "agent.token-budget:${LocalDate.now(clock)}:$modelName",
        level = AlertLevel.WARN,
        title = "오늘 AI 토큰 한도에 닿았습니다",
        lines = listOf(
            "모델: $modelName",
            "오늘 쓴 토큰: $used",
            "하루 한도: $dailyLimit",
            "내일 0시까지 에이전트 대화는 거절합니다. 한도는 aibo.agent.daily-token-budget 으로 바꿉니다.",
        ),
    )

    private fun key(): String = "$PREFIX:${LocalDate.now(clock)}:$modelName"

    companion object {
        private const val PREFIX = "aibo:agent:tokens"
        private val KEEP: Duration = Duration.ofDays(2)
    }
}
