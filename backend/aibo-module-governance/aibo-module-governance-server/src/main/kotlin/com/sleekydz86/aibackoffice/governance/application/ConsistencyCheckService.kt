package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditEvent
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.framework.web.core.trace.TraceIds
import com.sleekydz86.aibackoffice.governance.domain.ConsistencyCheck
import com.sleekydz86.aibackoffice.governance.domain.InconsistentApproval
import com.sleekydz86.aibackoffice.governance.infrastructure.client.ConsistencyIssueReporter
import com.sleekydz86.aibackoffice.governance.infrastructure.config.ConsistencyProperties
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.ConsistencyStore
import com.sleekydz86.aibackoffice.operation.api.IssueCreateRequest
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
    private val reporter: ConsistencyIssueReporter,
    private val audit: AuditRecorder,
    private val transactions: TransactionTemplate,
    private val properties: ConsistencyProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun check(): ConsistencyReport {
        val now = LocalDateTime.now(clock)
        val before = now.minus(properties.stuckAfter)
        val found = store.stuckApprovals(before, MAX_FINDINGS).map { ConsistencyCheck.APPROVAL_STUCK to it } +
            store.unnotifiedExpired(before, MAX_FINDINGS).map { ConsistencyCheck.EXPIRED_UNNOTIFIED to it }
        var created = 0
        var failed = 0
        found.forEach { (check, approval) ->
            runCatching { handle(check, approval, now) }
                .onSuccess { if (it) created++ }
                .onFailure {
                    failed++
                    log.warn("상태 어긋남을 기록하지 못했습니다. 다음 점검 때 다시 합니다. 점검={} 승인 요청={} 이유={}", check.name, approval.id, it.message)
                }
        }
        log.info("승인 요청 상태를 점검했습니다. 발견={} 새 이슈={} 실패={}", found.size, created, failed)
        return ConsistencyReport(found.size, created, failed)
    }

    private fun handle(check: ConsistencyCheck, approval: InconsistentApproval, now: LocalDateTime): Boolean {
        val recorded = requireNotNull(
            transactions.execute {
                val recorded = store.record(check.name, approval.id.toString(), now)
                if (recorded.newlyFound) audit.record(event(check, approval))
                recorded
            },
        )
        if (recorded.finding.issueId != null) return false
        val issueId = reporter.report(issue(check, approval), "consistency:${check.name}:${approval.id}")
        store.attachIssue(recorded.finding.id, issueId)
        return true
    }

    private fun event(check: ConsistencyCheck, approval: InconsistentApproval) = AuditEvent(
        traceId = TraceIds.current(),
        actorType = ActorType.SYSTEM,
        actorId = SYSTEM_ACTOR,
        service = SERVICE_NAME,
        action = check.action,
        resourceType = RESOURCE_TYPE,
        resourceId = approval.id.toString(),
        afterValue = mapOf(
            "approvalId" to approval.id,
            "toolName" to approval.toolName,
            "status" to approval.status,
            "requesterId" to approval.requesterId,
            "decidedAt" to approval.decidedAt?.toString(),
        ),
        result = AuditResult.SUCCESS,
        approvalId = approval.id,
    )

    private fun issue(check: ConsistencyCheck, approval: InconsistentApproval): IssueCreateRequest = when (check) {
        ConsistencyCheck.APPROVAL_STUCK -> IssueCreateRequest(
            type = ISSUE_TYPE,
            severity = "MEDIUM",
            contentId = null,
            title = "승인된 작업이 끝나지 않았습니다. 승인 요청 ${approval.id}번",
            description = describe(
                approval,
                if (approval.status == "FAILED") {
                    "승인 요청 ${approval.id}번은 승인되었지만 실행에 실패한 채 멈춰 있습니다."
                } else {
                    "승인 요청 ${approval.id}번은 승인되었지만 ${properties.stuckAfter.toMinutes()}분이 지나도록 실행이 끝나지 않았습니다."
                },
                "실행 결과를 확인하고 다시 요청할지 정리해 주세요.",
            ),
        )
        ConsistencyCheck.EXPIRED_UNNOTIFIED -> IssueCreateRequest(
            type = ISSUE_TYPE,
            severity = "LOW",
            contentId = null,
            title = "만료된 승인 요청의 알림이 요청자에게 가지 않았습니다. 승인 요청 ${approval.id}번",
            description = describe(
                approval,
                "승인 요청 ${approval.id}번은 기다리는 시간이 지나 만료되었지만 요청자 ${approval.requesterId}번에게 만료 알림이 없습니다.",
                "요청자에게 만료 사실을 알리고 감사 기록 전달이 밀려 있지 않은지 확인해 주세요.",
            ),
        )
    }

    private fun describe(approval: InconsistentApproval, situation: String, action: String): String = buildString {
        appendLine("하루 한 번 하는 상태 점검에서 찾았습니다.")
        appendLine(situation)
        appendLine("툴 ${approval.toolName}, 요청한 사람 ${approval.requesterId}번, 상태 ${approval.status}.")
        approval.scopeChannel?.let { appendLine("대상 채널 $it.") }
        approval.decidedAt?.let { appendLine("결정 일시 ${it.format(TIME)}.") }
        appendLine("점검은 데이터를 고치지 않았습니다.")
        append(action)
    }

    companion object {
        const val SYSTEM_ACTOR = "consistency-check"
        private const val SERVICE_NAME = "governance"
        private const val RESOURCE_TYPE = "approval"
        private const val ISSUE_TYPE = "CONSISTENCY"
        private const val MAX_FINDINGS = 500
        private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
