package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.governance.domain.AuditLog
import com.sleekydz86.aibackoffice.governance.domain.Notification
import com.sleekydz86.aibackoffice.governance.domain.NotificationKind
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.ApprovalStore
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.NotificationStore
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

@Component
class NotificationFactory(
    private val approvals: ApprovalStore,
    private val notifications: NotificationStore,
    private val jsonMapper: JsonMapper,
    private val alerts: ServiceAlerts = ServiceAlerts.NONE,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun fromAuditLogs(logs: List<AuditLog>) {
        val made = logs.mapNotNull { row ->
            runCatching { build(row) }
                .onFailure { log.warn("감사 기록으로 알림을 만들지 못했습니다. 작업={} 이유={}", row.action, it.message) }
                .getOrNull()
        }
        if (made.isEmpty()) return
        runCatching { notifications.insertAll(made) }
            .onFailure { log.warn("알림을 저장하지 못했습니다. 건수={} 이유={}", made.size, it.message) }
        made.forEach(::alert)
    }

    private fun alert(notification: Notification) {
        val level = ALERT_LEVELS[notification.kind] ?: return
        runCatching {
            alerts.send(
                ServiceAlert(
                    key = "approval:${notification.kind.name}:${notification.resourceId}",
                    level = level,
                    title = ALERT_TITLES.getValue(notification.kind),
                    lines = listOfNotNull(
                        notification.title,
                        notification.targetChannel?.let { "채널: $it" },
                        "백오피스 승인함에서 승인 요청 ${notification.resourceId}번을 열어 확인하세요.",
                    ),
                ),
            )
        }.onFailure { log.warn("승인 알림을 Discord로 넘기지 못했습니다. 이유={}", it.message) }
    }

    fun build(row: AuditLog): Notification? {
        if (row.result == AuditResult.DENIED) return null
        val actor = row.onBehalfOf ?: row.actorId
        return when (row.action) {
            "approval.request" -> approvalRequest(row)
            "approval.approve" -> toRequester(row, actor, NotificationKind.APPROVAL_APPROVED) { "승인 요청 ${it}번이 승인되었습니다." }
            "approval.reject" -> toRequester(row, actor, NotificationKind.APPROVAL_REJECTED) {
                "승인 요청 ${it}번이 반려되었습니다." + (row.reason?.let { reason -> " 이유: $reason" } ?: "")
            }
            "approval.expire" -> toRequester(row, actor, NotificationKind.APPROVAL_EXPIRED) { "승인 요청 ${it}번이 기다리는 시간이 지나 만료되었습니다." }
            "approval.execute" -> if (row.result == AuditResult.SUCCESS) {
                toRequester(row, actor, NotificationKind.APPROVAL_EXECUTED) { "승인 요청 ${it}번의 작업을 실행했습니다." }
            } else {
                toRequester(row, actor, NotificationKind.APPROVAL_FAILED) {
                    "승인 요청 ${it}번의 작업을 실행하지 못했습니다." + (row.reason?.let { reason -> " 이유: $reason" } ?: "")
                }
            }
            "issue.create", "issue.assign" -> issue(row, actor, "assigneeId", NotificationKind.ISSUE_ASSIGNED) { id, title ->
                "이슈 ${id}번이 나에게 배정되었습니다. $title"
            }
            "issue.resolve" -> issue(row, actor, "reporter", NotificationKind.ISSUE_RESOLVED) { id, title ->
                "내가 등록한 이슈 ${id}번이 해결되었습니다. $title"
            }
            else -> null
        }
    }

    private fun approvalRequest(row: AuditLog): Notification? {
        val approval = row.approvalId?.let(approvals::find) ?: return null
        val who = approval.requesterName ?: approval.requesterId
        val channel = approval.scopeChannel?.let { " 채널 $it." } ?: ""
        return Notification(
            id = null,
            kind = NotificationKind.APPROVAL_REQUEST,
            title = clip("승인 요청 ${approval.requireId()}번이 올라왔습니다. 툴 ${approval.toolName}, 요청한 사람 $who.$channel"),
            recipientId = null,
            targetPermission = Permissions.APPROVAL_DECIDE,
            targetChannel = approval.scopeChannel,
            excludeUserId = approval.requesterId,
            resourceType = APPROVAL,
            resourceId = approval.requireId().toString(),
            createdAt = row.createdAt,
        )
    }

    private fun toRequester(row: AuditLog, actor: String, kind: NotificationKind, title: (Long) -> String): Notification? {
        val approval = row.approvalId?.let(approvals::find) ?: return null
        if (approval.requesterId == actor) return null
        return direct(kind, clip(title(approval.requireId())), approval.requesterId, APPROVAL, approval.requireId().toString(), row)
    }

    private fun issue(row: AuditLog, actor: String, field: String, kind: NotificationKind, title: (String, String) -> String): Notification? {
        val after = row.afterJson?.let { jsonMapper.readValue(it, Map::class.java) } ?: return null
        val recipient = after[field]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (recipient == actor) return null
        val issueId = row.resourceId ?: after["id"]?.toString() ?: return null
        val issueTitle = after["title"]?.toString().orEmpty()
        return direct(kind, clip(title(issueId, issueTitle).trim()), recipient, ISSUE, issueId, row)
    }

    private fun direct(kind: NotificationKind, title: String, recipient: String, type: String, id: String, row: AuditLog) = Notification(
        id = null,
        kind = kind,
        title = title,
        recipientId = recipient,
        targetPermission = null,
        targetChannel = null,
        excludeUserId = null,
        resourceType = type,
        resourceId = id,
        createdAt = row.createdAt,
    )

    private fun clip(text: String): String = if (text.length <= MAX_TITLE) text else text.take(MAX_TITLE - 1) + "…"

    companion object {
        private const val APPROVAL = "approval"
        private const val ISSUE = "issue"
        private const val MAX_TITLE = 300
        private val ALERT_LEVELS = mapOf(
            NotificationKind.APPROVAL_REQUEST to AlertLevel.INFO,
            NotificationKind.APPROVAL_APPROVED to AlertLevel.INFO,
            NotificationKind.APPROVAL_REJECTED to AlertLevel.WARN,
            NotificationKind.APPROVAL_EXPIRED to AlertLevel.WARN,
            NotificationKind.APPROVAL_FAILED to AlertLevel.ERROR,
        )
        private val ALERT_TITLES = mapOf(
            NotificationKind.APPROVAL_REQUEST to "승인 요청이 올라왔습니다",
            NotificationKind.APPROVAL_APPROVED to "승인 요청을 승인했습니다",
            NotificationKind.APPROVAL_REJECTED to "승인 요청을 반려했습니다",
            NotificationKind.APPROVAL_EXPIRED to "승인 요청이 만료되었습니다",
            NotificationKind.APPROVAL_FAILED to "승인한 작업을 실행하지 못했습니다",
        )
    }
}
