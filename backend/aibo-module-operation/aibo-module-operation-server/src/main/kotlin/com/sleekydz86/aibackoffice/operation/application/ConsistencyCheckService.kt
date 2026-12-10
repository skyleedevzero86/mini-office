package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditEvent
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.framework.web.core.trace.TraceIds
import com.sleekydz86.aibackoffice.operation.domain.ConsistencyCheck
import com.sleekydz86.aibackoffice.operation.domain.IssueType
import com.sleekydz86.aibackoffice.operation.domain.PublishedHiddenSlot
import com.sleekydz86.aibackoffice.operation.domain.Severity
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.ConsistencyStore
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

data class ConsistencyReport(val found: Int, val issuesCreated: Int, val failed: Int)

@Service
class ConsistencyCheckService(
    private val store: ConsistencyStore,
    private val issues: IssueService,
    private val audit: AuditRecorder,
    private val transactions: TransactionTemplate,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun check(): ConsistencyReport {
        val now = LocalDateTime.now(clock)
        val slots = store.publishedHidden(now, MAX_FINDINGS)
        var created = 0
        var failed = 0
        slots.forEach { slot ->
            runCatching { transactions.execute { handle(slot, now) } ?: false }
                .onSuccess { if (it) created++ }
                .onFailure {
                    failed++
                    log.warn("상태 어긋남을 기록하지 못했습니다. 다음 점검 때 다시 합니다. 슬롯={} 이유={}", slot.slotId, it.message)
                }
        }
        log.info("편성 게시와 작품 노출 상태를 점검했습니다. 발견={} 새 이슈={} 실패={}", slots.size, created, failed)
        return ConsistencyReport(slots.size, created, failed)
    }

    private fun handle(slot: PublishedHiddenSlot, now: LocalDateTime): Boolean {
        val check = ConsistencyCheck.PUBLISHED_HIDDEN
        val recorded = store.record(check.name, slot.slotId.toString(), now)
        if (recorded.newlyFound) {
            audit.record(
                AuditEvent(
                    traceId = TraceIds.current(),
                    actorType = ActorType.SYSTEM,
                    actorId = SYSTEM_ACTOR,
                    service = SERVICE_NAME,
                    action = check.action,
                    resourceType = "schedule_slot",
                    resourceId = slot.slotId.toString(),
                    afterValue = mapOf(
                        "slotId" to slot.slotId,
                        "channelCode" to slot.channelCode,
                        "contentId" to slot.contentId,
                        "startAt" to slot.startAt.toString(),
                        "endAt" to slot.endAt.toString(),
                        "hiddenReason" to slot.reason,
                    ),
                    result = AuditResult.SUCCESS,
                ),
            )
        }
        if (recorded.finding.issueId != null) return false
        val issue = issues.createSystemIssue(
            SYSTEM_ACTOR,
            SystemIssueCommand(
                type = IssueType.CONSISTENCY,
                severity = Severity.HIGH,
                contentId = slot.contentId,
                title = "게시된 편성의 작품이 숨김 상태입니다. 슬롯 ${slot.slotId}번, 작품 ${slot.contentId}번",
                description = description(slot),
                channelCode = slot.channelCode,
            ),
        )
        store.attachIssue(recorded.finding.id, issue.id)
        return true
    }

    private fun description(slot: PublishedHiddenSlot): String = buildString {
        appendLine("하루 한 번 하는 상태 점검에서 찾았습니다.")
        appendLine("편성 슬롯 ${slot.slotId}번은 게시 상태인데 작품 ${slot.contentId}번은 숨김 상태입니다.")
        appendLine("채널 ${slot.channelCode}, 방송 ${slot.startAt.format(TIME)}부터 ${slot.endAt.format(TIME)}까지.")
        slot.reason?.let { appendLine("숨긴 이유: $it") }
        append("점검은 데이터를 고치지 않았습니다. 편성을 취소할지 숨김을 풀지 확인해 주세요.")
    }

    companion object {
        const val SYSTEM_ACTOR = "consistency-check"
        private const val SERVICE_NAME = "operation"
        private const val MAX_FINDINGS = 500
        private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
