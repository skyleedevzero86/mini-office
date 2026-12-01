package com.sleekydz86.aibackoffice.governance.integration

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.audit.config.AiboAuditProperties
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxRelay
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxStore
import com.sleekydz86.aibackoffice.framework.audit.core.AuditSink
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.TokenType
import com.sleekydz86.aibackoffice.governance.application.AuditLogService
import com.sleekydz86.aibackoffice.governance.application.AutomationCandidateView
import com.sleekydz86.aibackoffice.governance.application.ConsistencyCheckScheduler
import com.sleekydz86.aibackoffice.governance.application.ConsistencyCheckService
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.SchedulerLockStore
import com.sleekydz86.aibackoffice.governance.support.GovernanceIntegrationTestSupport
import com.sleekydz86.aibackoffice.governance.support.TestKey
import com.sleekydz86.aibackoffice.operation.api.IssueCreateRequest
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired

@Tag("integration")
class ConsistencyCheckIntegrationTest : GovernanceIntegrationTestSupport() {

    @Autowired
    private lateinit var checks: ConsistencyCheckService

    @Autowired
    private lateinit var scheduler: ConsistencyCheckScheduler

    @Autowired
    private lateinit var locks: SchedulerLockStore

    @Autowired
    private lateinit var auditLogs: AuditLogService

    @Autowired
    private lateinit var outbox: AuditOutboxStore

    @Autowired
    private lateinit var sink: AuditSink

    @Autowired
    private lateinit var auditProperties: AiboAuditProperties

    private val issueIds = AtomicLong(9000)

    @BeforeEach
    fun stubIssues() {
        whenever(issueReporter.report(any(), any())).thenAnswer { issueIds.incrementAndGet() }
    }

    private fun approval(status: String, decidedAt: LocalDateTime?, expiresAt: LocalDateTime, requesterId: String = "21"): Long {
        val key = TestKey()
        db.insertApproval(key, status, requesterId, decidedAt, expiresAt, "test-${UUID.randomUUID()}")
        return key.id!!
    }

    private fun auditor() = LoginUser(
        "40", "감사 담당", null, emptySet(), setOf(Permissions.AUDIT_READ), emptySet(), 0, null, TokenType.USER, null, ActorType.HUMAN, "token",
    )

    @Test
    @DisplayName("실행이 멈춘 승인과 알림 없이 만료된 승인마다 이슈를 하나씩 만들고 다시 돌려도 이슈는 늘지 않는다")
    fun findingsCreateOneIssueEach() {
        // given
        val now = LocalDateTime.now(Zones.SEOUL)
        val failed = approval("FAILED", now.minusHours(1), now.plusHours(20))
        val stuck = approval("APPROVED", now.minusHours(1), now.plusHours(20))
        val expired = approval("EXPIRED", now.minusHours(1), now.minusHours(1), requesterId = "22")
        val approvalsBefore = db.selectApprovalRows()
        val notificationsBefore = db.selectNotificationRows()

        // when
        checks.check()
        val firstFailed = db.selectFinding("APPROVAL_STUCK", failed.toString())
        checks.check()

        // then
        assertNotNull(firstFailed!!.issueId)
        assertEquals(1, firstFailed.foundCount)
        assertEquals(2, db.selectFinding("APPROVAL_STUCK", failed.toString())!!.foundCount)
        assertEquals(2, db.selectFinding("APPROVAL_STUCK", stuck.toString())!!.foundCount)
        val expiredFinding = db.selectFinding("EXPIRED_UNNOTIFIED", expired.toString())!!
        assertEquals(2, expiredFinding.foundCount)
        assertNotNull(expiredFinding.issueId)
        verify(issueReporter, times(1)).report(any(), eq("consistency:APPROVAL_STUCK:$failed"))
        verify(issueReporter, times(1)).report(any(), eq("consistency:APPROVAL_STUCK:$stuck"))
        val request = argumentCaptor<IssueCreateRequest>()
        verify(issueReporter, times(1)).report(request.capture(), eq("consistency:EXPIRED_UNNOTIFIED:$expired"))
        assertEquals("CONSISTENCY", request.firstValue.type)
        assertTrue(request.firstValue.title.contains("승인 요청 ${expired}번"))
        assertEquals(1L, db.countOutboxByAction("consistency.approval_stuck", failed.toString()))
        assertEquals(1L, db.countOutboxByAction("consistency.expired_unnotified", expired.toString()))
        assertEquals(approvalsBefore, db.selectApprovalRows())
        assertEquals(notificationsBefore, db.selectNotificationRows())
    }

    @Test
    @DisplayName("방금 승인한 요청과 알림이 간 만료 요청과 정상 실행된 요청은 어긋남으로 보지 않는다")
    fun consistentApprovalsAreIgnored() {
        // given
        val now = LocalDateTime.now(Zones.SEOUL)
        val justApproved = approval("APPROVED", now.minusMinutes(1), now.plusHours(20))
        val notified = approval("EXPIRED", now.minusHours(1), now.minusHours(1), requesterId = "23")
        db.insertNotification("APPROVAL_EXPIRED", "23", notified.toString())
        val executed = approval("EXECUTED", now.minusHours(1), now.plusHours(20))

        // when
        checks.check()

        // then
        assertNull(db.selectFinding("APPROVAL_STUCK", justApproved.toString()))
        assertNull(db.selectFinding("EXPIRED_UNNOTIFIED", notified.toString()))
        assertNull(db.selectFinding("APPROVAL_STUCK", executed.toString()))
        verify(issueReporter, never()).report(any(), eq("consistency:APPROVAL_STUCK:$justApproved"))
    }

    @Test
    @DisplayName("operation 호출이 실패하면 이슈 번호를 비워 두고 다음 점검에서 같은 키로 다시 부른다")
    fun failedReportIsRetriedWithSameKey() {
        // given
        val now = LocalDateTime.now(Zones.SEOUL)
        val failed = approval("FAILED", now.minusHours(2), now.plusHours(20))
        val key = "consistency:APPROVAL_STUCK:$failed"
        whenever(issueReporter.report(any(), eq(key))).thenThrow(IllegalStateException("연결 실패")).thenReturn(8888L)

        // when
        checks.check()
        val afterFailure = db.selectFinding("APPROVAL_STUCK", failed.toString())
        checks.check()

        // then
        assertNull(afterFailure!!.issueId)
        assertEquals(8888L, db.selectFinding("APPROVAL_STUCK", failed.toString())!!.issueId)
        verify(issueReporter, times(2)).report(any(), eq(key))
        assertEquals(1L, db.countOutboxByAction("consistency.approval_stuck", failed.toString()))
    }

    @Test
    @DisplayName("상태 어긋남 감사 기록은 자동화 후보 화면에 종류별 횟수로 나온다")
    fun findingsAppearAsAutomationCandidates() {
        // given
        val now = LocalDateTime.now(Zones.SEOUL)
        approval("FAILED", now.minusHours(1), now.plusHours(20))
        approval("FAILED", now.minusHours(1), now.plusHours(20))
        checks.check()
        val relay = AuditOutboxRelay(outbox, sink, auditProperties.copy(relayEnabled = true))
        repeat(RELAY_ROUNDS) { relay.relay() }

        // when
        val candidates = auditLogs.automationCandidates(auditor(), 7, 10)

        // then
        val stuck = candidates.single { it.action == "consistency.approval_stuck" }
        assertEquals(AutomationCandidateView.KIND_CONSISTENCY, stuck.kind)
        assertTrue(stuck.count >= 2)
        assertTrue(candidates.filter { it.kind == AutomationCandidateView.KIND_REPEATED_WORK }.none { it.action.startsWith("consistency.") })
    }

    @Test
    @DisplayName("하루에 한 번만 잠금을 얻고 같은 날 다시 얻으려 하면 거절된다")
    fun lockRunsOncePerDay() {
        // given
        val name = "test-lock-${UUID.randomUUID()}"
        val now = LocalDateTime.now(Zones.SEOUL)

        // when
        val first = locks.tryAcquire(name, now, Duration.ofMinutes(30))
        val whileRunning = locks.tryAcquire(name, now.plusMinutes(1), Duration.ofMinutes(30))
        locks.complete(name, now.toLocalDate())
        val sameDay = locks.tryAcquire(name, now.plusMinutes(2), Duration.ofMinutes(30))
        val firstRun = scheduler.runOnce()
        val secondRun = scheduler.runOnce()

        // then
        assertTrue(first)
        assertFalse(whileRunning)
        assertFalse(sameDay)
        assertTrue(firstRun)
        assertFalse(secondRun)
    }

    companion object {
        private const val RELAY_ROUNDS = 20
    }
}
