package com.sleekydz86.aibackoffice.agent.application

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Zones
import java.time.Clock
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class AgentAvailabilityTest {

    private fun at(seoulTime: String) = Clock.fixed(Instant.parse("2026-12-02T${seoulTime}:00+09:00"), Zones.SEOUL)

    @Test
    @DisplayName("운영 시간 안이면 열려 있고 밖이면 운영 시간 안내와 함께 SERVICE_CLOSED 로 막는다")
    fun serviceHours() {
        // given
        val inside = AgentAvailability(true, "09:00-18:00", "claude-haiku-5-5", at("10:30"))
        val outside = AgentAvailability(true, "09:00-18:00", "claude-haiku-5-5", at("18:00"))

        // when
        val error = assertThrows<BusinessException> { outside.requireOpen() }

        // then
        assertTrue(inside.status().open)
        assertNull(inside.status().message)
        assertEquals(ErrorCode.SERVICE_CLOSED, error.code)
        assertEquals("AI 상담 운영 시간이 아닙니다. 운영 시간 09:00~18:00 에 다시 이용해 주세요.", error.message)
        assertEquals("09:00-18:00", outside.status().serviceHours)
    }

    @Test
    @DisplayName("스위치를 끄면 시간과 상관없이 닫히고 시간 제한이 없으면 늘 열린다")
    fun switchAndNoHours() {
        // given
        val off = AgentAvailability(false, "", "claude-haiku-5-5", at("10:30"))
        val always = AgentAvailability(true, "", "dummy-ops", at("03:00"))

        // when
        val offStatus = off.status()

        // then
        assertFalse(offStatus.open)
        assertEquals("지금은 AI 상담을 쉬고 있습니다. 운영 시간에 다시 이용해 주세요.", offStatus.message)
        assertTrue(always.status().open)
        assertNull(always.status().serviceHours)
    }

    @Test
    @DisplayName("밤을 넘기는 운영 시간도 다루고 형식이 틀리면 서버가 뜨지 않게 알린다")
    fun overnightAndInvalid() {
        // given
        val night = AgentAvailability(true, "22:00-02:00", "gpt-6-luna", at("23:30"))
        val morning = AgentAvailability(true, "22:00-02:00", "gpt-6-luna", at("09:00"))

        // when
        val invalid = assertThrows<IllegalStateException> { AgentAvailability(true, "아홉시부터", "gpt-6-luna") }

        // then
        assertTrue(night.status().open)
        assertFalse(morning.status().open)
        assertTrue(invalid.message!!.contains("09:00-18:00"))
    }
}
