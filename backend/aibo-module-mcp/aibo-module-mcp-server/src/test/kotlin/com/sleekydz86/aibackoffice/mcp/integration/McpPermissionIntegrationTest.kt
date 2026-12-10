package com.sleekydz86.aibackoffice.mcp.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.mcp.domain.ToolAccess
import com.sleekydz86.aibackoffice.mcp.support.McpIntegrationSupport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@Tag("integration")
class McpPermissionIntegrationTest : McpIntegrationSupport() {

    private val viewerPerms = listOf(Permissions.CONTENT_READ, Permissions.SCHEDULE_READ, Permissions.ISSUE_READ)

    @Test
    @DisplayName("tools/list 는 권한이 허락하는 툴만 보여 주고 승인과 반려 툴은 누구에게도 보이지 않는다")
    fun listsOnlyPermittedTools() {
        // given
        val viewer = userToken("11", viewerPerms, listOf("TVN"))
        val operator = userToken("12", Permissions.ALL, listOf("TVN", "MNET"))

        // when
        val viewerTools = listTools(viewer)
        val operatorTools = listTools(operator)

        // then
        assertEquals(
            setOf(
                "content_search_titles", "content_get_title", "content_find_by_external_id", "content_search_tmdb_candidates",
                "content_get_quality_report", "content_get_migration_status", "content_find_missing_episodes", "content_compare_tmdb", "content_get_co_stars", "content_get_person_credits", "content_find_duplicate_titles", "schedule_list_slots", "schedule_find_conflicts",
                "issue_search", "issue_get", "approval_list_pending", "approval_get", "revert_change",
            ),
            viewerTools.toSet(),
        )
        assertEquals(34, operatorTools.size)
        assertTrue(viewerTools.size < operatorTools.size)
        assertTrue(ToolAccess.NEVER_EXPOSED.none { it in viewerTools || it in operatorTools })
        assertTrue(operatorTools.containsAll(listOf("schedule_publish_slot", "exposure_hide_content", "issue_create")))
    }

    @Test
    @DisplayName("권한 없는 툴을 부르면 PERMISSION_DENIED 이고 아래 서비스는 부르지 않으며 DENIED 감사 기록이 남는다")
    fun permissionDeniedIsAudited() {
        // given
        val viewer = userToken("11", viewerPerms, listOf("TVN"))

        // when
        val result = callTool(viewer, "issue_create", mapOf("type" to "META_ERROR", "severity" to "LOW", "title" to "제목", "description" to "본문"))

        // then
        assertEquals(false, result["ok"])
        assertEquals("PERMISSION_DENIED", result["code"])
        verify(clients, never()).operation(any())
        val audit = auditPayloads().single()
        assertEquals("mcp.tool.call", audit["action"])
        assertEquals("DENIED", audit["result"])
        assertEquals("mcp_tool", audit["resourceType"])
        assertEquals("issue_create", audit["resourceId"])
        assertEquals("11", audit["actorId"])
        assertEquals("PERMISSION_DENIED", (audit["afterValue"] as Map<*, *>)["code"])
    }

    @Test
    @DisplayName("맡지 않은 채널에서 툴을 부르면 SCOPE_DENIED 이고 그 거절도 DENIED 감사 기록으로 남는다")
    fun scopeDeniedIsAudited() {
        // given
        val viewer = userToken("11", viewerPerms, listOf("TVN"))

        // when
        val result = callTool(
            viewer,
            "schedule_find_conflicts",
            mapOf("channelCode" to "MNET", "contentId" to 300, "startAt" to "2026-12-10T21:00:00+09:00", "endAt" to "2026-12-10T22:00:00+09:00"),
        )

        // then
        assertEquals(false, result["ok"])
        assertEquals("SCOPE_DENIED", result["code"])
        verifyNoInteractions(operation)
        verify(clients, never()).operation(any())
        val audit = auditPayloads().single()
        assertEquals("DENIED", audit["result"])
        assertEquals("schedule_find_conflicts", audit["resourceId"])
        assertEquals(result["message"], audit["reason"])
        val after = audit["afterValue"] as Map<*, *>
        assertEquals("SCOPE_DENIED", after["code"])
        assertEquals("MNET", (after["arguments"] as Map<*, *>)["channelCode"])
    }

    @Test
    @DisplayName("승인 툴 이름으로 불러도 실행되지 않고 승인 요청도 만들어지지 않는다")
    fun approveToolCannotBeCalled() {
        // given
        val operator = userToken("12", Permissions.ALL, listOf("TVN"))

        // when
        val response = rpc(operator, "tools/call", mapOf("name" to "approval_approve", "arguments" to mapOf("approvalId" to 1)))

        // then
        assertEquals(200, response.statusCode())
        val body = read(response.body())
        val result = body["result"] as? Map<*, *>
        assertTrue(body["error"] != null || result?.get("isError") == true, response.body())
        assertFalse(response.body().contains("\"ok\":true"))
        verifyNoInteractions(approvals)
        verify(clients, never()).operation(any())
    }

    @Test
    @DisplayName("토큰이 없으면 401, 서비스 토큰으로 /mcp 를 부르면 403 이다")
    fun rejectsMissingAndServiceTokens() {
        // given
        val service = serviceToken("7", Permissions.ALL, listOf("TVN"))

        // when
        val anonymous = rpc(null, "tools/list")
        val asService = rpc(service, "tools/list")

        // then
        assertEquals(401, anonymous.statusCode())
        assertEquals(403, asService.statusCode())
    }
}
