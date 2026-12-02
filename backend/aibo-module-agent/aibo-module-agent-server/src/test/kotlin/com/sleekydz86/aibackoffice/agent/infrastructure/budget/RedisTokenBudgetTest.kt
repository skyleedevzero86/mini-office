package com.sleekydz86.aibackoffice.agent.infrastructure.budget

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.common.Zones
import java.time.Clock
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations

class RedisTokenBudgetTest {

    private val values = mock<ValueOperations<String, String>>()
    private val template = mock<StringRedisTemplate>().also { whenever(it.opsForValue()).thenReturn(values) }
    private val provider = mock<ObjectProvider<StringRedisTemplate>>().also { whenever(it.getObject()).thenReturn(template) }
    private val clock = Clock.fixed(Instant.parse("2026-12-02T07:00:00Z"), Zones.SEOUL)
    private val sent = mutableListOf<ServiceAlert>()
    private val budget = RedisTokenBudget(provider, 100, "claude-sonnet-5-5", ServiceAlerts { sent += it }, clock)

    @Test
    @DisplayName("오늘 쓴 토큰이 한도에 닿으면 새 대화 요청을 429 로 거절하고 알림을 보낸다")
    fun rejectsWhenExhausted() {
        // given
        whenever(values.get("aibo:agent:tokens:2026-12-02:claude-sonnet-5-5")).thenReturn("100")

        // when
        val error = assertThrows<BusinessException> { budget.requireRemaining() }

        // then
        assertEquals(ErrorCode.TOO_MANY_REQUESTS, error.code)
        assertEquals("오늘 AI 토큰 한도에 닿았습니다", sent.single().title)
    }

    @Test
    @DisplayName("한도 아래면 그대로 보내고 쓴 토큰을 서울 날짜 키에 더하며 한도를 넘는 순간에 한 번만 알린다")
    fun recordsUsage() {
        // given
        whenever(values.get("aibo:agent:tokens:2026-12-02:claude-sonnet-5-5")).thenReturn("40")
        whenever(values.increment(eq("aibo:agent:tokens:2026-12-02:claude-sonnet-5-5"), eq(60L))).thenReturn(100L)
        whenever(values.increment(eq("aibo:agent:tokens:2026-12-02:claude-sonnet-5-5"), eq(5L))).thenReturn(105L)

        // when
        budget.requireRemaining()
        budget.record(60)
        budget.record(5)

        // then
        assertEquals(1, sent.size)
    }

    @Test
    @DisplayName("한도를 0 으로 두면 검사하지 않는다")
    fun disabledWhenZero() {
        // given
        val off = RedisTokenBudget(provider, 0, "claude-sonnet-5-5", ServiceAlerts { sent += it }, clock)
        whenever(values.get(any())).thenReturn("999999")

        // when
        off.requireRemaining()
        off.record(10)

        // then
        assertEquals(0, sent.size)
    }
}
