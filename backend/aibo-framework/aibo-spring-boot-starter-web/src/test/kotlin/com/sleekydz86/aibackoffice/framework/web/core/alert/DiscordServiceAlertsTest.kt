package com.sleekydz86.aibackoffice.framework.web.core.alert

import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.framework.web.config.AiboAlertAutoConfiguration
import com.sleekydz86.aibackoffice.framework.web.config.AiboAlertProperties
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class DiscordServiceAlertsTest {

    private val properties = AiboAlertProperties(enabled = true, discordWebhookUrl = "https://discord.invalid/api/webhooks/1/x", quietPeriod = Duration.ofMinutes(5))
    private val start = Instant.parse("2026-12-02T06:00:00Z")

    @Test
    @DisplayName("같은 알림은 조용한 시간 안에 한 번만 보내고 그 뒤 첫 알림에 묶은 건수를 붙인다")
    fun throttlesSameKey() {
        // given
        val alerts = DiscordServiceAlerts(properties, "aibo-auth", sender = {})

        // when
        val first = alerts.admit("auth.lock:a", start)
        val second = alerts.admit("auth.lock:a", start.plusSeconds(60))
        val third = alerts.admit("auth.lock:a", start.plusSeconds(120))
        val other = alerts.admit("auth.lock:b", start.plusSeconds(120))
        val afterQuiet = alerts.admit("auth.lock:a", start.plusSeconds(301))

        // then
        assertEquals(0, first)
        assertNull(second)
        assertNull(third)
        assertEquals(0, other)
        assertEquals(2, afterQuiet)
    }

    @Test
    @DisplayName("보내는 본문에는 서비스 이름과 서울 시각과 추적 번호가 들어가고 사람 호출은 막는다")
    fun buildsPayload() {
        // given
        val alerts = DiscordServiceAlerts(properties, "aibo-governance", sender = {})
        val alert = ServiceAlert("approval:1", AlertLevel.ERROR, "승인한 작업을 실행하지 못했습니다", listOf("@everyone 실행 실패"))

        // when
        val payload = alerts.payload(alert, 3, "trace-1234", start)

        // then
        assertEquals("aibo 서비스 알림 aibo-governance", payload["username"])
        assertEquals(mapOf("parse" to emptyList<String>()), payload["allowed_mentions"])
        val embed = (payload["embeds"] as List<*>).single() as Map<*, *>
        assertEquals("🔴 승인한 작업을 실행하지 못했습니다", embed["title"])
        val description = embed["description"].toString()
        assertTrue(description.contains("@​everyone"))
        assertTrue(description.contains("같은 알림 3건은 묶어서"))
        assertEquals("aibo-governance · 2026-12-02 15:00:00 · 추적 번호 trace-1234", (embed["footer"] as Map<*, *>)["text"])
    }

    @Test
    @DisplayName("알림은 업무를 멈추지 않게 따로 보내고 보내기에 실패해도 예외를 밖으로 던지지 않는다")
    fun sendsAsynchronously() {
        // given
        val sent = CopyOnWriteArrayList<Map<String, Any?>>()
        val latch = CountDownLatch(2)
        val alerts = DiscordServiceAlerts(properties, "aibo-agent", sender = { payload ->
            sent += payload
            latch.countDown()
            throw IllegalStateException("디스코드 응답 없음")
        })

        // when
        alerts.send(ServiceAlert("agent.llm:a", AlertLevel.ERROR, "AI 모델 호출에 실패했습니다"))
        alerts.send(ServiceAlert("agent.llm:b", AlertLevel.ERROR, "AI 모델 호출에 실패했습니다"))

        // then
        assertTrue(latch.await(3, TimeUnit.SECONDS))
        assertEquals(2, sent.size)
        alerts.destroy()
    }

    @Test
    @DisplayName("켜는 값이나 웹훅 주소가 없으면 아무것도 보내지 않는 알림을 쓴다")
    fun inactiveWithoutSettings() {
        // given
        val configuration = AiboAlertAutoConfiguration()

        // when
        val disabled = configuration.serviceAlerts(AiboAlertProperties(enabled = false, discordWebhookUrl = "https://discord.invalid/x"), "aibo-auth")
        val noUrl = configuration.serviceAlerts(AiboAlertProperties(enabled = true, discordWebhookUrl = " "), "aibo-auth")

        // then
        assertSame(ServiceAlerts.NONE, disabled)
        assertSame(ServiceAlerts.NONE, noUrl)
    }

    @Test
    @DisplayName("이메일은 앞 두 글자만 남기고 가린다")
    fun masksEmail() {
        // when
        val masked = ServiceAlerts.maskEmail("scheduler@demo.local")

        // then
        assertEquals("sc***@demo.local", masked)
    }
}
