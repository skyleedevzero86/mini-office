package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.operation.application.ConsistencyCheckScheduler
import com.sleekydz86.aibackoffice.operation.application.ConsistencyCheckService
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.SchedulerLockStore
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import com.sleekydz86.aibackoffice.operation.support.TestKey
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class ConsistencyCheckIntegrationTest : OperationIntegrationTestSupport() {

    @Autowired
    private lateinit var checks: ConsistencyCheckService

    @Autowired
    private lateinit var scheduler: ConsistencyCheckScheduler

    @Autowired
    private lateinit var locks: SchedulerLockStore

    private fun slot(contentId: Long, status: String, startAt: LocalDateTime, endAt: LocalDateTime): Long {
        val key = TestKey()
        db.insertSlot(key, "TVN", contentId, startAt, endAt, status)
        return key.id!!
    }

    @Test
    @DisplayName("게시된 편성의 작품이 숨김이면 이슈를 하나 만들고 다시 돌려도 이슈는 늘지 않고 발견 횟수만 오른다")
    fun publishedSlotOfHiddenContentCreatesOneIssue() {
        // given
        val now = LocalDateTime.now(Zones.SEOUL)
        val contentId = nextContentId()
        val slotId = slot(contentId, "PUBLISHED", now.plusHours(1), now.plusHours(2))
        db.insertHiddenExposure(contentId, "권리 문제", 3)
        val slotsBefore = db.selectSlotRows()
        val exposuresBefore = db.selectExposureRows()

        // when
        val first = checks.check()
        val firstFinding = db.selectFinding("PUBLISHED_HIDDEN", slotId.toString())
        checks.check()

        // then
        assertTrue(first.issuesCreated >= 1)
        assertNotNull(firstFinding!!.issueId)
        assertEquals(1, firstFinding.foundCount)
        assertEquals(1L, db.countIssues("CONSISTENCY", contentId))
        val finding = db.selectFinding("PUBLISHED_HIDDEN", slotId.toString())!!
        assertEquals(2, finding.foundCount)
        assertEquals(firstFinding.issueId, finding.issueId)
        assertEquals(1L, db.countOutboxByAction("consistency.published_hidden", slotId.toString()))
        assertEquals(1L, db.countOutboxByAction("issue.create", finding.issueId.toString()))
        assertEquals(slotsBefore, db.selectSlotRows())
        assertEquals(exposuresBefore, db.selectExposureRows())
    }

    @Test
    @DisplayName("초안 편성이나 이미 끝난 편성이나 노출 중인 작품은 어긋남으로 보지 않는다")
    fun consistentRowsAreIgnored() {
        // given
        val now = LocalDateTime.now(Zones.SEOUL)
        val hidden = nextContentId()
        db.insertHiddenExposure(hidden, "권리 문제", 3)
        val draft = slot(hidden, "DRAFT", now.plusHours(3), now.plusHours(4))
        val ended = slot(hidden, "PUBLISHED", now.minusHours(3), now.minusHours(2))
        val visible = slot(nextContentId(), "PUBLISHED", now.plusHours(5), now.plusHours(6))

        // when
        checks.check()

        // then
        assertNull(db.selectFinding("PUBLISHED_HIDDEN", draft.toString()))
        assertNull(db.selectFinding("PUBLISHED_HIDDEN", ended.toString()))
        assertNull(db.selectFinding("PUBLISHED_HIDDEN", visible.toString()))
        assertEquals(0L, db.countIssues("CONSISTENCY", hidden))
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

    @Test
    @DisplayName("다른 서비스는 내부 주소로 상태 어긋남 이슈를 만들고 같은 키로 다시 불러도 이슈는 하나다")
    fun serviceCreatesConsistencyIssueOnce() {
        // given
        val token = bearer("svc:governance", emptyList(), emptyList(), service = true)
        val contentId = nextContentId()
        val body = """{"type":"CONSISTENCY","severity":"MEDIUM","contentId":$contentId,"title":"승인된 작업이 끝나지 않았습니다","description":"점검 결과"}"""
        val key = "consistency:APPROVAL_STUCK:$contentId"

        // when
        val first = mockMvc.perform(
            post("/internal/operation/issues").header(HttpHeaders.AUTHORIZATION, token).header(Headers.IDEMPOTENCY_KEY, key)
                .contentType(MediaType.APPLICATION_JSON).content(body),
        ).andExpect(status().isOk).andExpect(jsonPath("$.type").value("CONSISTENCY")).andReturn()
        val second = mockMvc.perform(
            post("/internal/operation/issues").header(HttpHeaders.AUTHORIZATION, token).header(Headers.IDEMPOTENCY_KEY, key)
                .contentType(MediaType.APPLICATION_JSON).content(body),
        ).andExpect(status().isOk).andReturn()
        val userCall = mockMvc.perform(
            post("/internal/operation/issues").header(HttpHeaders.AUTHORIZATION, bearer("7", listOf("issue:write"), listOf("TVN")))
                .contentType(MediaType.APPLICATION_JSON).content(body),
        )

        // then
        assertEquals(idOf(first), idOf(second))
        assertEquals(1L, db.countIssues("CONSISTENCY", contentId))
        userCall.andExpect(status().isForbidden)
    }
}
