package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.RiskLevel
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.governance.domain.ApprovalRequest
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatus
import com.sleekydz86.aibackoffice.governance.domain.AuditLog
import com.sleekydz86.aibackoffice.governance.domain.Notification
import com.sleekydz86.aibackoffice.governance.domain.NotificationKind
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.ApprovalStore
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.NotificationStore
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

class NotificationFactoryTest {

    private val now = LocalDateTime.of(2026, 11, 29, 10, 0)
    private val approvals = mock<ApprovalStore>()
    private val store = mock<NotificationStore>()
    private val jsonMapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    private val factory = NotificationFactory(approvals, store, jsonMapper)

    private fun approval(channel: String? = "TVN") = ApprovalRequest(
        12, "schedule_publish", "{}", RiskLevel.WRITE_HIGH, "5", "편성 담당", ActorType.HUMAN, null, channel, null,
        ApprovalStatus.PENDING, null, null, null, now.plusHours(1), "k1", null, null, now,
    )

    private fun log(
        action: String,
        actorId: String = "9",
        result: AuditResult = AuditResult.SUCCESS,
        after: String? = null,
        resourceId: String? = "12",
        reason: String? = null,
    ) = AuditLog(1, null, ActorType.HUMAN, actorId, null, "governance", action, null, resourceId, null, after, result, reason, 12, now)

    @Test
    @DisplayName("승인 요청은 같은 채널을 맡은 승인 권한자에게 가고 요청한 본인은 받지 않는다")
    fun approvalRequestTargetsApprovers() {
        // given
        whenever(approvals.find(12)).thenReturn(approval())

        // when
        val made = factory.build(log("approval.request", actorId = "5", result = AuditResult.PENDING))!!

        // then
        assertEquals(NotificationKind.APPROVAL_REQUEST, made.kind)
        assertNull(made.recipientId)
        assertEquals(Permissions.APPROVAL_DECIDE, made.targetPermission)
        assertEquals("TVN", made.targetChannel)
        assertEquals("5", made.excludeUserId)
        assertTrue(made.title.contains("12번"))
    }

    @Test
    @DisplayName("승인, 반려, 만료, 실행 결과는 요청한 사람에게 간다")
    fun decisionsGoToRequester() {
        // given
        whenever(approvals.find(12)).thenReturn(approval())

        // when
        val approved = factory.build(log("approval.approve"))!!
        val rejected = factory.build(log("approval.reject", reason = "시간이 겹칩니다"))!!
        val expired = factory.build(log("approval.expire", actorId = "system"))!!
        val executed = factory.build(log("approval.execute"))!!
        val failed = factory.build(log("approval.execute", result = AuditResult.FAILED, reason = "권한이 회수되었습니다"))!!

        // then
        assertEquals(
            listOf(
                NotificationKind.APPROVAL_APPROVED, NotificationKind.APPROVAL_REJECTED, NotificationKind.APPROVAL_EXPIRED,
                NotificationKind.APPROVAL_EXECUTED, NotificationKind.APPROVAL_FAILED,
            ),
            listOf(approved, rejected, expired, executed, failed).map { it.kind },
        )
        listOf(approved, rejected, expired, executed, failed).forEach { assertEquals("5", it.recipientId) }
        assertTrue(rejected.title.contains("시간이 겹칩니다"))
        assertTrue(failed.title.contains("권한이 회수되었습니다"))
    }

    @Test
    @DisplayName("이슈 배정은 담당자에게, 해결은 등록한 사람에게 가고 자기가 한 일은 알리지 않는다")
    fun issueNotifications() {
        // when
        val assigned = factory.build(log("issue.assign", after = "{\"id\":3,\"title\":\"재생 오류\",\"assigneeId\":7}", resourceId = "3"))!!
        val resolved = factory.build(log("issue.resolve", after = "{\"id\":3,\"title\":\"재생 오류\",\"reporter\":\"4\"}", resourceId = "3"))!!
        val selfAssigned = factory.build(log("issue.assign", actorId = "7", after = "{\"assigneeId\":7}", resourceId = "3"))
        val createdWithoutAssignee = factory.build(log("issue.create", after = "{\"id\":3,\"assigneeId\":null}", resourceId = "3"))

        // then
        assertEquals(NotificationKind.ISSUE_ASSIGNED, assigned.kind)
        assertEquals("7", assigned.recipientId)
        assertEquals("issue", assigned.resourceType)
        assertTrue(assigned.title.contains("재생 오류"))
        assertEquals(NotificationKind.ISSUE_RESOLVED, resolved.kind)
        assertEquals("4", resolved.recipientId)
        assertNull(selfAssigned)
        assertNull(createdWithoutAssignee)
    }

    @Test
    @DisplayName("거절된 기록과 알림 대상이 아닌 작업은 건너뛰고 나머지만 저장한다")
    fun skipsOthers() {
        // given
        whenever(approvals.find(12)).thenReturn(approval())

        // when
        factory.fromAuditLogs(
            listOf(
                log("approval.approve", result = AuditResult.DENIED),
                log("schedule.publish"),
                log("approval.approve"),
            ),
        )

        // then
        val saved = argumentCaptor<List<Notification>>()
        verify(store).insertAll(saved.capture())
        assertEquals(1, saved.firstValue.size)
    }

    @Test
    @DisplayName("알림 저장이 실패해도 감사 기록 받기는 멈추지 않는다")
    fun storeFailureIsSwallowed() {
        // given
        whenever(approvals.find(12)).thenReturn(approval())
        whenever(store.insertAll(any())).thenThrow(IllegalStateException("db down"))

        // when
        factory.fromAuditLogs(listOf(log("approval.approve")))

        // then
        verify(store).insertAll(any())
    }

    @Test
    @DisplayName("승인 요청과 실행 실패는 Discord 알림으로도 넘기고 이슈 알림과 실행 완료는 넘기지 않는다")
    fun approvalEventsGoToServiceAlerts() {
        // given
        val sent = mutableListOf<ServiceAlert>()
        val alerting = NotificationFactory(approvals, store, jsonMapper, ServiceAlerts { sent += it })
        whenever(approvals.find(12)).thenReturn(approval())

        // when
        alerting.fromAuditLogs(
            listOf(
                log("approval.request", actorId = "5", result = AuditResult.PENDING),
                log("approval.execute"),
                log("approval.execute", result = AuditResult.FAILED, reason = "권한이 회수되었습니다"),
                log("issue.assign", after = """{"id":3,"assigneeId":"7","title":"재생 멈춤"}""", resourceId = "3"),
            ),
        )

        // then
        assertEquals(listOf(AlertLevel.INFO, AlertLevel.ERROR), sent.map { it.level })
        assertEquals("approval:APPROVAL_REQUEST:12", sent[0].key)
        assertTrue(sent[0].lines.contains("채널: TVN"))
        assertEquals("승인한 작업을 실행하지 못했습니다", sent[1].title)
    }
}
