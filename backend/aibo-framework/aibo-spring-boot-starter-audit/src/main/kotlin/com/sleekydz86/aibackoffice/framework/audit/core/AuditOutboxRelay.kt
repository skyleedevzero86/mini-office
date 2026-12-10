package com.sleekydz86.aibackoffice.framework.audit.core

import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.framework.audit.config.AiboAuditProperties
import java.time.Duration
import java.time.LocalDateTime
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled

open class AuditOutboxRelay(
    private val store: AuditOutboxStore,
    private val sink: AuditSink,
    private val properties: AiboAuditProperties,
    private val alerts: ServiceAlerts = ServiceAlerts.NONE,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${aibo.audit.relay-delay:3s}")
    open fun relay() {
        if (!properties.relayEnabled) return
        val rows = store.claim(properties.batchSize, properties.lease)
        if (rows.isEmpty()) return
        try {
            sink.send(rows.map { it.payload })
            store.markSent(rows.map { it.id })
        } catch (exception: Exception) {
            log.warn("감사 기록 {}건을 보내지 못했습니다. 나중에 다시 보냅니다. 이유={}", rows.size, exception.message)
            val now = LocalDateTime.now()
            val stopped = rows.filter { row ->
                val giveUp = row.retryCount + 1 >= properties.maxRetries
                if (giveUp) log.error("감사 기록을 {}번 보내지 못해 멈췄습니다. 번호={}", properties.maxRetries, row.id)
                store.markRetry(row, now.plus(backoff(row.retryCount + 1)), giveUp)
                giveUp
            }
            if (stopped.isNotEmpty()) {
                alerts.send(
                    ServiceAlert(
                        key = "audit.outbox.stopped",
                        level = AlertLevel.ERROR,
                        title = "감사 기록 전송을 멈췄습니다",
                        lines = listOf(
                            "${properties.maxRetries}번 보내지 못한 감사 기록 ${stopped.size}건을 FAILED 로 멈췄습니다.",
                            "멈춘 기록 번호: ${stopped.take(10).joinToString(", ") { it.id.toString() }}",
                            "마지막 이유: ${exception.message ?: "알 수 없음"}",
                            "governance 서비스가 살아 있는지 확인한 뒤 audit_outbox 표의 FAILED 기록을 다시 보내야 합니다.",
                        ),
                    ),
                )
            }
        }
    }

    companion object {
        private val MAX_BACKOFF: Duration = Duration.ofMinutes(10)

        fun backoff(attempt: Int): Duration {
            val seconds = 1L shl attempt.coerceIn(0, 20)
            return Duration.ofSeconds(seconds).coerceAtMost(MAX_BACKOFF)
        }
    }
}
