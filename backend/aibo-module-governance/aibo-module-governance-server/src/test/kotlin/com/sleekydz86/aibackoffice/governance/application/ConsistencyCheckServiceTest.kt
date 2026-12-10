package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditEvent
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.governance.domain.ConsistencyFinding
import com.sleekydz86.aibackoffice.governance.domain.InconsistentApproval
import com.sleekydz86.aibackoffice.governance.infrastructure.client.ConsistencyIssueReporter
import com.sleekydz86.aibackoffice.governance.infrastructure.config.ConsistencyProperties
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.ConsistencyStore
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.RecordedFinding
import com.sleekydz86.aibackoffice.operation.api.IssueCreateRequest
import java.time.Clock
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.SimpleTransactionStatus
import org.springframework.transaction.support.TransactionTemplate

class ConsistencyCheckServiceTest {

    private val now = LocalDateTime.of(2026, 12, 4, 6, 30)
    private val clock = Clock.fixed(now.atZone(Zones.SEOUL).toInstant(), Zones.SEOUL)
    private val before = now.minusMinutes(10)

    private val store = mock<ConsistencyStore>()
    private val reporter = mock<ConsistencyIssueReporter>()
    private val audit = mock<AuditRecorder>()
    private val transactions = TransactionTemplate(
        mock<PlatformTransactionManager> { on { getTransaction(anyOrNull()) } doReturn SimpleTransactionStatus() },
    )
    private val service = ConsistencyCheckService(store, reporter, audit, transactions, ConsistencyProperties(), clock)

    private fun approval(id: Long, status: String, requesterId: String = "21") =
        InconsistentApproval(id, "schedule_publish_slot", status, requesterId, "TVN", now.minusHours(1), now.plusHours(1))

    private fun finding(id: Long, check: String, target: Long, issueId: Long?, count: Int) =
        ConsistencyFinding(id, check, target.toString(), issueId, count)

    @Test
    @DisplayName("멈춘 승인과 알림 없는 만료를 찾으면 감사 기록을 남기고 operation 에 이슈를 하나씩 만든다")
    fun newFindingsReportIssues() {
        // given
        whenever(store.stuckApprovals(before, 500)).thenReturn(listOf(approval(5, "FAILED")))
        whenever(store.unnotifiedExpired(before, 500)).thenReturn(listOf(approval(6, "EXPIRED", "22")))
        whenever(store.record("APPROVAL_STUCK", "5", now)).thenReturn(RecordedFinding(finding(1, "APPROVAL_STUCK", 5, null, 1), true))
        whenever(store.record("EXPIRED_UNNOTIFIED", "6", now)).thenReturn(RecordedFinding(finding(2, "EXPIRED_UNNOTIFIED", 6, null, 1), true))
        whenever(reporter.report(any(), eq("consistency:APPROVAL_STUCK:5"))).thenReturn(101)
        whenever(reporter.report(any(), eq("consistency:EXPIRED_UNNOTIFIED:6"))).thenReturn(102)

        // when
        val report = service.check()

        // then
        assertEquals(ConsistencyReport(2, 2, 0), report)
        verify(store).attachIssue(1, 101)
        verify(store).attachIssue(2, 102)
        val requests = argumentCaptor<IssueCreateRequest>()
        verify(reporter, times(2)).report(requests.capture(), any())
        assertTrue(requests.allValues.all { it.type == "CONSISTENCY" })
        assertTrue(requests.allValues[0].description.contains("실행에 실패한 채 멈춰"))
        assertTrue(requests.allValues[1].description.contains("요청자 22번"))
        verify(audit).record(argThat<AuditEvent> { action == "consistency.approval_stuck" && actorType == ActorType.SYSTEM && approvalId == 5L })
        verify(audit).record(argThat<AuditEvent> { action == "consistency.expired_unnotified" && approvalId == 6L })
    }

    @Test
    @DisplayName("이미 이슈 번호가 있는 어긋남은 다시 찾아도 operation 을 부르지 않는다")
    fun knownFindingIsNotReportedAgain() {
        // given
        whenever(store.stuckApprovals(before, 500)).thenReturn(listOf(approval(5, "APPROVED")))
        whenever(store.record("APPROVAL_STUCK", "5", now)).thenReturn(RecordedFinding(finding(1, "APPROVAL_STUCK", 5, 101, 2), false))

        // when
        val report = service.check()

        // then
        assertEquals(ConsistencyReport(1, 0, 0), report)
        verify(reporter, never()).report(any(), any())
        verify(audit, never()).record(any<AuditEvent>())
    }

    @Test
    @DisplayName("operation 호출이 실패하면 이슈 번호를 붙이지 않고 실패로 센다")
    fun reportFailureLeavesIssueEmpty() {
        // given
        whenever(store.stuckApprovals(before, 500)).thenReturn(listOf(approval(5, "FAILED")))
        whenever(store.record("APPROVAL_STUCK", "5", now)).thenReturn(RecordedFinding(finding(1, "APPROVAL_STUCK", 5, null, 1), true))
        whenever(reporter.report(any(), any())).thenThrow(IllegalStateException("연결 실패"))

        // when
        val report = service.check()

        // then
        assertEquals(ConsistencyReport(1, 0, 1), report)
        verify(store, never()).attachIssue(any(), any())
    }
}
