package com.sleekydz86.aibackoffice.mcp.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.mcp.application.ApprovalDraft
import com.sleekydz86.aibackoffice.mcp.support.McpIntegrationSupport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@Tag("integration")
class ChannelBoundaryIntegrationTest : McpIntegrationSupport() {

    private val operatorPerms = listOf(
        Permissions.SCHEDULE_READ,
        Permissions.SCHEDULE_DRAFT,
        Permissions.SCHEDULE_PUBLISH,
        Permissions.ISSUE_READ,
    )

    @Test
    @DisplayName("채널 없이 편성 목록을 찾으면 채널 값 없이 사용자 본인 토큰과 담당 채널을 그대로 넘겨 아래 서비스가 범위를 거른다")
    fun listWithoutChannelForwardsUserScopes() {
        // given
        val token = userToken("21", operatorPerms, listOf("TVN"))
        whenever(operation.slots(anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), any(), any())).thenReturn(listed(slot(1, "TVN")))

        // when
        val result = callTool(token, "schedule_list_slots", emptyMap())

        // then
        assertEquals(true, result["ok"])
        verify(operation).slots(eq(null), eq(null), eq(null), eq(null), eq(0), eq(20))
        val forwarded = argumentCaptor<LoginUser>()
        verify(clients).operation(forwarded.capture())
        assertEquals(token, forwarded.firstValue.rawToken)
        assertEquals(setOf("TVN"), forwarded.firstValue.scopes)
        assertFalse(forwarded.firstValue.service)
    }

    @Test
    @DisplayName("맡지 않은 채널의 편성 목록은 소문자로 적어도 SCOPE_DENIED 로 막고 아래 서비스를 부르지 않는다")
    fun listOtherChannelIsDenied() {
        // given
        val token = userToken("21", operatorPerms, listOf("TVN"))

        // when
        val upper = callTool(token, "schedule_list_slots", mapOf("channelCode" to "MNET"))
        val lower = callTool(token, "schedule_list_slots", mapOf("channelCode" to "mnet"))

        // then
        assertEquals("SCOPE_DENIED", upper["code"])
        assertEquals("SCOPE_DENIED", lower["code"])
        verifyNoInteractions(operation)
        assertEquals(listOf("DENIED", "DENIED"), auditPayloads().map { it["result"] })
    }

    @Test
    @DisplayName("이슈 찾기는 받은 채널 값을 그대로 넘기고 채널 검사는 사용자 본인 토큰으로 operation 이 한다")
    fun issueSearchForwardsUserToken() {
        // given
        val token = userToken("21", operatorPerms, listOf("TVN"))
        whenever(operation.issues(anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), any(), any(), anyOrNull()))
            .thenReturn(listed(mapOf("id" to 5, "type" to "PLAYBACK_ERROR", "title" to "재생 안 됨", "description" to "본문")))

        // when
        val result = callTool(token, "issue_search", mapOf("status" to "OPEN", "channelCode" to "MNET"))

        // then
        assertEquals(true, result["ok"])
        verify(operation).issues(eq(null), eq(null), eq("OPEN"), eq(null), eq(null), eq(0), eq(20), eq("MNET"))
        val forwarded = argumentCaptor<LoginUser>()
        verify(clients).operation(forwarded.capture())
        assertEquals(token, forwarded.firstValue.rawToken)
        assertEquals(setOf("TVN"), forwarded.firstValue.scopes)
        val data = result["data"] as Map<*, *>
        val item = (data["items"] as List<*>).single() as Map<*, *>
        assertNull(item["title"])
        assertEquals("재생 안 됨", (((result["untrusted"] as Map<*, *>)["content"] as List<*>).single() as Map<*, *>)["title"])
    }

    @Test
    @DisplayName("다른 채널 편성을 게시하려 하면 승인 요청을 만들기 전에 SCOPE_DENIED 로 막는다")
    fun publishOnOtherChannelRejectedBeforeApproval() {
        // given
        val token = userToken("21", operatorPerms, listOf("TVN"))
        whenever(operation.slot(40)).thenReturn(slot(40, "MNET"))

        // when
        val result = callTool(token, "schedule_publish_slot", mapOf("slotId" to 40, "reason" to "게시"))

        // then
        assertEquals("SCOPE_DENIED", result["code"])
        verifyNoInteractions(approvals)
        verify(operation, never()).conflicts(any(), any(), anyOrNull(), any(), any(), anyOrNull())
        verify(operation, never()).publish(any(), anyOrNull(), anyOrNull())
        assertEquals("DENIED", auditPayloads().single()["result"])
    }

    @Test
    @DisplayName("다른 채널에 편성 초안을 만들려 하면 만들지 않고 SCOPE_DENIED 로 막는다")
    fun draftOnOtherChannelRejected() {
        // given
        val token = userToken("21", operatorPerms, listOf("TVN"))

        // when
        val result = callTool(
            token,
            "schedule_create_draft",
            mapOf("channelCode" to "MNET", "contentId" to 300, "startAt" to "2026-12-10T21:00:00+09:00", "endAt" to "2026-12-10T22:00:00+09:00"),
        )

        // then
        assertEquals("SCOPE_DENIED", result["code"])
        verifyNoInteractions(operation)
        verifyNoInteractions(approvals)
    }

    @Test
    @DisplayName("담당 채널 편성을 게시하려 하면 승인 요청을 올리고 PENDING_APPROVAL 을 돌려준다")
    fun publishOnOwnChannelRequestsApproval() {
        // given
        val token = userToken("21", operatorPerms, listOf("TVN"))
        whenever(operation.slot(41)).thenReturn(slot(41, "TVN"))
        whenever(operation.conflicts(any(), any(), anyOrNull(), any(), any(), anyOrNull())).thenReturn(emptyList())
        whenever(approvals.request(any(), any())).thenReturn(pendingApproval(77, "schedule_publish_slot", "TVN"))

        // when
        val result = callTool(token, "schedule_publish_slot", mapOf("slotId" to 41, "reason" to "게시"))

        // then
        assertEquals("PENDING_APPROVAL", result["code"])
        assertEquals(77, (result["approvalId"] as Number).toInt())
        val draft = argumentCaptor<ApprovalDraft>()
        verify(approvals).request(any(), draft.capture())
        assertEquals("TVN", draft.firstValue.scopeChannel)
        assertEquals("게시", draft.firstValue.reason)
        verify(operation, never()).publish(any(), anyOrNull(), anyOrNull())
        assertEquals("PENDING", auditPayloads().single()["result"])
    }

    @Test
    @DisplayName("승인 뒤 요청자가 그 채널 담당에서 빠졌으면 실행 직전에 SCOPE_DENIED 로 막고 게시하지 않는다")
    fun lostChannelBlocksApprovedExecution() {
        // given
        whenever(operation.slot(10)).thenReturn(slot(10, "TVN"))
        val token = serviceToken("21", listOf(Permissions.SCHEDULE_PUBLISH), listOf("OCN"))

        // when
        val result = executeResult(token, 601, "schedule_publish_slot", mapOf("slotId" to 10, "reason" to "게시"))

        // then
        assertEquals("SCOPE_DENIED", result["code"])
        verify(operation, never()).conflicts(any(), any(), anyOrNull(), any(), any(), anyOrNull())
        verify(operation, never()).publish(any(), anyOrNull(), anyOrNull())
        val audit = auditPayloads().single()
        assertEquals("DENIED", audit["result"])
        assertEquals(601, (audit["approvalId"] as Number).toInt())
    }
}
