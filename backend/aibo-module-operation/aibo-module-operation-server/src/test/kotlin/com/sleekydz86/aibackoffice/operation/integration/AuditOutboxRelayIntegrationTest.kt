package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.audit.config.AiboAuditProperties
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxRelay
import com.sleekydz86.aibackoffice.framework.audit.core.AuditOutboxStore
import com.sleekydz86.aibackoffice.framework.audit.core.AuditSink
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import com.sleekydz86.aibackoffice.operation.support.OutboxState
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class AuditOutboxRelayIntegrationTest : OperationIntegrationTestSupport() {

    @Autowired
    private lateinit var store: AuditOutboxStore

    @Autowired
    private lateinit var sink: AuditSink

    @Autowired
    private lateinit var properties: AiboAuditProperties

    private lateinit var relay: AuditOutboxRelay

    @BeforeEach
    fun prepare() {
        db.deleteAuditOutbox()
        GOVERNANCE.reset()
        whenever(serviceTokenProvider.token()).thenReturn("relay-service-token")
        relay = AuditOutboxRelay(store, sink, properties.copy(relayEnabled = true))
    }

    private fun createDraft(): Long {
        val day = nextDay()
        val token = bearer("7", listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_DRAFT), listOf("TVN"))
        return idOf(
            mockMvc.perform(
                post("/api/operation/schedule-slots")
                    .header(HttpHeaders.AUTHORIZATION, token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(draftJson("TVN", nextContentId(), "12", day.atTime(9, 0), day.atTime(10, 0))),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn(),
        )
    }

    private fun outboxIdFor(slotId: Long): Long =
        db.selectOutboxId("schedule.draft.create", slotId.toString())!!

    private fun state(outboxId: Long): OutboxState =
        db.selectOutboxState(outboxId)!!

    private fun makeDue(outboxId: Long) {
        db.updateOutboxNextRetryAt(outboxId, LocalDateTime.now().minusSeconds(1))
    }

    @Test
    @DisplayName("governance 가 내려가 있어도 업무 호출은 성공하고 감사 기록은 PENDING 으로 남아 다음 시도가 잡힌다")
    fun businessCallSucceedsWhileGovernanceIsDown() {
        // given
        GOVERNANCE.respondWith(503)
        val slotId = createDraft()
        val outboxId = outboxIdFor(slotId)
        assertEquals("PENDING", state(outboxId).status)
        val before = LocalDateTime.now()
        val sentBefore = GOVERNANCE.requests.size

        // when
        relay.relay()

        // then
        val after = state(outboxId)
        assertEquals("PENDING", after.status)
        assertEquals(1, after.retryCount)
        assertTrue(after.nextRetryAt.isAfter(before))
        assertEquals(sentBefore + 1, GOVERNANCE.requests.size)
        val slots = db.countSlotsById(slotId)
        assertEquals(1L, slots)
    }

    @Test
    @DisplayName("다음 시도 시각 전에는 다시 보내지 않고 governance 가 살아나면 보내서 SENT 로 바꾼다")
    fun relaySendsAfterGovernanceRecovers() {
        // given
        GOVERNANCE.respondWith(503)
        val slotId = createDraft()
        val outboxId = outboxIdFor(slotId)
        relay.relay()
        val failedCalls = GOVERNANCE.requests.size
        GOVERNANCE.respondWith(200)
        relay.relay()
        assertEquals(failedCalls, GOVERNANCE.requests.size)
        assertEquals("PENDING", state(outboxId).status)
        makeDue(outboxId)

        // when
        relay.relay()

        // then
        assertEquals("SENT", state(outboxId).status)
        assertEquals(failedCalls + 1, GOVERNANCE.requests.size)
        val delivered = GOVERNANCE.requests.last()
        assertEquals("Bearer relay-service-token", delivered.authorization)
        assertTrue(delivered.body.startsWith("["))
        assertTrue(delivered.body.contains("schedule.draft.create"))
        assertTrue(delivered.body.replace(" ", "").contains("\"resourceId\":\"$slotId\""))
    }

    @Test
    @DisplayName("governance 가 처음부터 살아 있으면 한 번에 보내고 SENT 로 바꾼다")
    fun relaySendsImmediatelyWhenGovernanceIsUp() {
        // given
        val slotId = createDraft()
        val outboxId = outboxIdFor(slotId)

        // when
        relay.relay()

        // then
        val after = state(outboxId)
        assertEquals("SENT", after.status)
        assertEquals(0, after.retryCount)
        assertEquals(1, GOVERNANCE.requests.size)
    }

    @Test
    @DisplayName("정해진 횟수만큼 계속 실패하면 FAILED 로 멈추고 더는 보내지 않는다")
    fun relayGivesUpAfterMaxRetries() {
        // given
        GOVERNANCE.respondWith(503)
        val slotId = createDraft()
        val outboxId = outboxIdFor(slotId)
        db.updateOutboxRetryCount(outboxId, properties.maxRetries - 1)

        // when
        relay.relay()
        val failedCalls = GOVERNANCE.requests.size
        makeDue(outboxId)
        GOVERNANCE.respondWith(200)
        relay.relay()

        // then
        val after = state(outboxId)
        assertEquals("FAILED", after.status)
        assertEquals(properties.maxRetries, after.retryCount)
        assertEquals(failedCalls, GOVERNANCE.requests.size)
    }
}
