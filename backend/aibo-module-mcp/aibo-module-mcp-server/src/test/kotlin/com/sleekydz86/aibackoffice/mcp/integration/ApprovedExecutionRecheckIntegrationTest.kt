package com.sleekydz86.aibackoffice.mcp.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.redis.core.RedisKeys
import com.sleekydz86.aibackoffice.mcp.support.McpIntegrationSupport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@Tag("integration")
class ApprovedExecutionRecheckIntegrationTest : McpIntegrationSupport() {

    private val arguments = mapOf<String, Any?>("slotId" to 10, "reason" to "주말 특집 편성")

    private fun stubPublishableSlot() {
        var published = false
        whenever(operation.slot(10)).thenAnswer { slot(10, "TVN", if (published) "PUBLISHED" else "DRAFT") }
        whenever(operation.conflicts(any(), any(), anyOrNull(), any(), any(), anyOrNull())).thenReturn(emptyList())
        whenever(operation.publish(eq(10L), anyOrNull(), anyOrNull())).thenAnswer {
            published = true
            slot(10, "TVN", "PUBLISHED")
        }
    }

    @Test
    @DisplayName("승인 뒤 요청자 권한이 빠졌으면 실행 직전에 PERMISSION_DENIED 로 막고 아래 서비스는 부르지 않는다")
    fun revokedPermissionBlocksExecution() {
        // given
        stubPublishableSlot()
        val token = serviceToken("7", listOf(Permissions.SCHEDULE_READ), listOf("TVN"))

        // when
        val result = executeResult(token, 501, "schedule_publish_slot", arguments)

        // then
        assertEquals(false, result["ok"])
        assertEquals("PERMISSION_DENIED", result["code"])
        verify(clients, never()).operation(any())
        verify(operation, never()).publish(any(), anyOrNull(), anyOrNull())
        val audit = auditPayloads().single()
        assertEquals("mcp.tool.execute_approved", audit["action"])
        assertEquals("DENIED", audit["result"])
        assertEquals(501, (audit["approvalId"] as Number).toInt())
        assertEquals("7", audit["onBehalfOf"])
        assertEquals("SYSTEM", audit["actorType"])
    }

    @Test
    @DisplayName("승인 뒤 편성 충돌이 생겼으면 schedule_publish_slot 은 CONFLICT 로 끝나고 게시는 부르지 않는다")
    fun newConflictBlocksPublish() {
        // given
        whenever(operation.slot(10)).thenReturn(slot(10, "TVN"))
        whenever(operation.conflicts(any(), any(), anyOrNull(), any(), any(), anyOrNull()))
            .thenReturn(listOf(mapOf("type" to "OVERLAP", "message" to "같은 시간에 다른 편성이 있습니다.")))
        val token = serviceToken("7", listOf(Permissions.SCHEDULE_PUBLISH), listOf("TVN"))

        // when
        val result = executeResult(token, 502, "schedule_publish_slot", arguments)

        // then
        assertEquals(false, result["ok"])
        assertEquals("CONFLICT", result["code"])
        assertEquals("같은 시간에 다른 편성이 있습니다.", result["message"])
        verify(operation, never()).publish(any(), anyOrNull(), anyOrNull())
        assertEquals(0, db.countChangeRecords())
        assertEquals("FAILED", auditPayloads().single()["result"])
    }

    @Test
    @DisplayName("같은 승인을 두 번 실행해도 게시는 한 번만 부르고 두 번째는 처음 결과를 그대로 돌려준다")
    fun executesOnlyOnce() {
        // given
        stubPublishableSlot()
        val token = serviceToken("7", listOf(Permissions.SCHEDULE_PUBLISH), listOf("TVN"))

        // when
        val first = executeResult(token, 503, "schedule_publish_slot", arguments)
        val second = executeResult(token, 503, "schedule_publish_slot", arguments)

        // then
        assertEquals(true, first["ok"])
        assertEquals(503, (first["approvalId"] as Number).toInt())
        assertEquals(first, second)
        verify(operation, times(1)).publish(10L, 503L, "approval:503")
        val stored = redis.opsForValue().get(RedisKeys.approvalExecution(503))
        assertNotNull(stored)
        assertEquals(first, read(stored!!))
        val change = db.selectChangeRecord()!!
        assertEquals(503L, (change["approval_id"] as Number).toLong())
        assertEquals("schedule_publish_slot", change["tool_name"])
        assertEquals("SLOT", change["target_type"])
        assertEquals("10", change["target_id"])
        assertEquals("TVN", change["scope_channel"])
        assertEquals("7", change["changed_by"])
        assertEquals((first["changeId"] as Number).toLong(), db.selectChangeRecordId())
        assertEquals(1, auditPayloads().size)
        assertEquals("SUCCESS", auditPayloads().single()["result"])
    }

    @Test
    @DisplayName("사용자 토큰으로 승인 실행 주소를 부르면 403 이다")
    fun userTokenCannotExecute() {
        // given
        val token = userToken("7", Permissions.ALL, listOf("TVN"))

        // when
        val response = execute(token, 504, "schedule_publish_slot", arguments)

        // then
        assertEquals(403, response.statusCode())
        verify(clients, never()).operation(any())
    }
}
