package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditEvent
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.operation.domain.ConsistencyFinding
import com.sleekydz86.aibackoffice.operation.domain.IssueStatus
import com.sleekydz86.aibackoffice.operation.domain.IssueType
import com.sleekydz86.aibackoffice.operation.domain.PublishedHiddenSlot
import com.sleekydz86.aibackoffice.operation.domain.Severity
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.ConsistencyStore
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.RecordedFinding
import java.time.Clock
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.SimpleTransactionStatus
import org.springframework.transaction.support.TransactionTemplate

class ConsistencyCheckServiceTest {

    private val now = LocalDateTime.of(2026, 12, 4, 6, 30)
    private val clock = Clock.fixed(now.atZone(Zones.SEOUL).toInstant(), Zones.SEOUL)

    private val store = mock<ConsistencyStore>()
    private val issues = mock<IssueService>()
    private val audit = mock<AuditRecorder>()
    private val transactions = TransactionTemplate(
        mock<PlatformTransactionManager> { on { getTransaction(anyOrNull()) } doReturn SimpleTransactionStatus() },
    )
    private val service = ConsistencyCheckService(store, issues, audit, transactions, clock)

    private val slot = PublishedHiddenSlot(31, "TVN", 700, now.plusHours(1), now.plusHours(2), "권리 문제")

    private fun issueView(id: Long) = IssueView(
        id, IssueType.CONSISTENCY, Severity.HIGH, IssueStatus.OPEN, 700, "TVN", "제목", "본문", ConsistencyCheckService.SYSTEM_ACTOR,
        null, null, now.atZone(Zones.SEOUL).toOffsetDateTime(), null,
    )

    @Test
    @DisplayName("처음 찾은 어긋남은 감사 기록을 남기고 이슈를 하나 만들어 번호를 붙인다")
    fun newFindingCreatesIssue() {
        // given
        whenever(store.publishedHidden(now, 500)).thenReturn(listOf(slot))
        whenever(store.record("PUBLISHED_HIDDEN", "31", now)).thenReturn(RecordedFinding(ConsistencyFinding(5, "PUBLISHED_HIDDEN", "31", null, 1), true))
        whenever(issues.createSystemIssue(any(), any())).thenReturn(issueView(77))

        // when
        val report = service.check()

        // then
        assertEquals(ConsistencyReport(1, 1, 0), report)
        val command = argumentCaptor<SystemIssueCommand>()
        verify(issues).createSystemIssue(eq(ConsistencyCheckService.SYSTEM_ACTOR), command.capture())
        assertEquals(IssueType.CONSISTENCY, command.firstValue.type)
        assertEquals(700L, command.firstValue.contentId)
        assertEquals(true, command.firstValue.title.contains("슬롯 31번"))
        verify(store).attachIssue(5, 77)
        verify(audit).record(argThat<AuditEvent> { action == "consistency.published_hidden" && actorType == ActorType.SYSTEM && resourceId == "31" })
    }

    @Test
    @DisplayName("이미 이슈를 만든 어긋남은 다시 찾아도 이슈와 감사 기록을 더 만들지 않는다")
    fun repeatedFindingDoesNotDuplicate() {
        // given
        whenever(store.publishedHidden(now, 500)).thenReturn(listOf(slot))
        whenever(store.record("PUBLISHED_HIDDEN", "31", now)).thenReturn(RecordedFinding(ConsistencyFinding(5, "PUBLISHED_HIDDEN", "31", 77, 2), false))

        // when
        val report = service.check()

        // then
        assertEquals(ConsistencyReport(1, 0, 0), report)
        verify(issues, never()).createSystemIssue(any(), any())
        verify(store, never()).attachIssue(any(), any())
        verify(audit, never()).record(any<AuditEvent>())
    }

    @Test
    @DisplayName("한 건이 실패해도 나머지는 계속 점검한다")
    fun failureOfOneDoesNotStopOthers() {
        // given
        val other = slot.copy(slotId = 32, contentId = 701)
        whenever(store.publishedHidden(now, 500)).thenReturn(listOf(slot, other))
        whenever(store.record("PUBLISHED_HIDDEN", "31", now)).thenThrow(IllegalStateException("저장 실패"))
        whenever(store.record("PUBLISHED_HIDDEN", "32", now)).thenReturn(RecordedFinding(ConsistencyFinding(6, "PUBLISHED_HIDDEN", "32", null, 1), true))
        whenever(issues.createSystemIssue(any(), any())).thenReturn(issueView(78))

        // when
        val report = service.check()

        // then
        assertEquals(ConsistencyReport(2, 1, 1), report)
        verify(store).attachIssue(6, 78)
    }
}
