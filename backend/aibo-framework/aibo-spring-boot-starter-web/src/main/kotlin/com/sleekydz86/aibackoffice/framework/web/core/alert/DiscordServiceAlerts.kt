package com.sleekydz86.aibackoffice.framework.web.core.alert

import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.web.config.AiboAlertProperties
import com.sleekydz86.aibackoffice.framework.web.core.trace.TraceIds
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient

class DiscordServiceAlerts(
    private val properties: AiboAlertProperties,
    private val serviceName: String,
    private val clock: Clock = Clock.systemUTC(),
    private val sender: (Map<String, Any?>) -> Unit = defaultSender(properties),
) : ServiceAlerts, DisposableBean {

    private val log = LoggerFactory.getLogger(javaClass)
    private val windows = ConcurrentHashMap<String, Window>()
    private val executor = ThreadPoolExecutor(
        1,
        1,
        0,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(properties.queueCapacity.coerceAtLeast(1)),
        { runnable -> Thread(runnable, "aibo-alert").apply { isDaemon = true } },
        { _, _ -> log.warn("보낼 알림이 너무 많이 쌓여 이번 알림은 버립니다.") },
    )

    override fun send(alert: ServiceAlert) {
        val now = clock.instant()
        val suppressed = admit(alert.key, now) ?: return
        val payload = payload(alert, suppressed, TraceIds.current(), now)
        executor.execute {
            try {
                sender(payload)
            } catch (error: Exception) {
                log.warn("Discord로 서비스 알림을 보내지 못했습니다. 알림={} 이유={}", alert.key, error.message)
            }
        }
    }

    fun admit(key: String, now: Instant): Int? {
        var suppressed: Int? = null
        windows.compute(key) { _, current ->
            if (current == null || !now.isBefore(current.sentAt.plus(properties.quietPeriod))) {
                suppressed = current?.suppressed?.get() ?: 0
                Window(now, AtomicInteger())
            } else {
                current.suppressed.incrementAndGet()
                current
            }
        }
        if (windows.size > MAX_KEYS) windows.entries.removeIf { now.isAfter(it.value.sentAt.plus(properties.quietPeriod)) }
        return suppressed
    }

    fun payload(alert: ServiceAlert, suppressed: Int, traceId: String?, now: Instant): Map<String, Any?> {
        val lines = buildList {
            addAll(alert.lines)
            if (suppressed > 0) add("직전 ${properties.quietPeriod.toMinutes()}분 동안 같은 알림 ${suppressed}건은 묶어서 보내지 않았습니다.")
        }
        val footer = buildString {
            append(serviceName)
            append(" · ")
            append(TIME.format(now.atZone(Zones.SEOUL)))
            traceId?.let { append(" · 추적 번호 ").append(it) }
        }
        return linkedMapOf(
            "username" to clip("${properties.username} $serviceName", 80),
            "allowed_mentions" to mapOf("parse" to emptyList<String>()),
            "embeds" to listOf(
                linkedMapOf(
                    "title" to clip("${ICONS.getValue(alert.level)} ${clean(alert.title)}", 250),
                    "description" to clip(lines.joinToString("\n") { clean(it) }, 3500),
                    "color" to COLORS.getValue(alert.level),
                    "footer" to mapOf("text" to footer),
                    "timestamp" to now.toString(),
                ),
            ),
        )
    }

    override fun destroy() {
        executor.shutdown()
        executor.awaitTermination(3, TimeUnit.SECONDS)
    }

    private data class Window(val sentAt: Instant, val suppressed: AtomicInteger)

    companion object {
        private const val MAX_KEYS = 1000
        private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        private val ICONS = mapOf(AlertLevel.INFO to "🔔", AlertLevel.WARN to "⚠️", AlertLevel.ERROR to "🔴")
        private val COLORS = mapOf(AlertLevel.INFO to 5793266, AlertLevel.WARN to 16753920, AlertLevel.ERROR to 15548997)

        private fun clean(text: String): String = text.replace("@", "@​").replace("`", "'")

        private fun clip(text: String, max: Int): String = if (text.length <= max) text else text.take(max - 1) + "…"

        private fun defaultSender(properties: AiboAlertProperties): (Map<String, Any?>) -> Unit {
            val factory = SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(properties.timeout)
                setReadTimeout(properties.timeout)
            }
            val client = RestClient.builder().requestFactory(factory).build()
            val url = properties.discordWebhookUrl.trim()
            return { payload ->
                client.post().uri(url).contentType(MediaType.APPLICATION_JSON).body(payload).retrieve().toBodilessEntity()
            }
        }
    }
}
